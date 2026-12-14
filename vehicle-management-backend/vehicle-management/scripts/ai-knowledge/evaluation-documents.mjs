/** Consolidated evaluation documents; never reads or writes the runtime knowledge corpus. */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createHash } from 'node:crypto';
import { gunzipSync } from 'node:zlib';

export const evaluationDirectory = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../docs/ai-knowledge/phase-0/authoring/evaluation');
const mapName = 'evaluation-document-map.json';
const digest = value => createHash('sha256').update(value).digest('hex');
const escaped = value => value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/** Verify the recorded hash before accepting Git's LF/CRLF text conversion. Never normalizes content or BOMs. */
export function matchTextSnapshot(bytes, expectedSha256) {
  if (digest(bytes) === expectedSha256) return { matched: true, normalization: 'NONE' };
  const text = bytes.toString('utf8');
  if (!Buffer.from(text, 'utf8').equals(bytes)) return { matched: false, normalization: null };
  const lf = text.replace(/\r\n/g, '\n');
  if (digest(Buffer.from(lf)) === expectedSha256) return { matched: true, normalization: 'CRLF_TO_LF' };
  if (digest(Buffer.from(lf.replace(/\n/g, '\r\n'))) === expectedSha256) return { matched: true, normalization: 'LF_TO_CRLF' };
  return { matched: false, normalization: null };
}

export function loadDocumentMap(directory = evaluationDirectory) {
  const file = path.join(directory, mapName);
  if (!fs.existsSync(file)) return null;
  const map = JSON.parse(fs.readFileSync(file, 'utf8'));
  if (map.schemaVersion !== 1 || map.consolidatedFile !== 'EVALUATION.vi.md'
      || map.archiveFile !== 'evaluation-history.json.gz' || !map.documents || Array.isArray(map.documents)) {
    throw new Error('Invalid evaluation document map');
  }
  for (const [name, entry] of Object.entries(map.documents)) {
    if (!/^[a-zA-Z0-9][a-zA-Z0-9._-]*\.md$/.test(name) || !/^[a-z0-9-]+$/.test(entry.anchor)
        || !/^[a-f0-9]{64}$/.test(entry.originalSha256) || !/^[a-f0-9]{64}$/.test(entry.contentSha256)) {
      throw new Error(`Invalid evaluation document entry: ${name}`);
    }
  }
  return map;
}

export function rewriteEvaluationLinks(text, directory = evaluationDirectory, sourceName = null, suppliedMap = null) {
  const map = suppliedMap ?? loadDocumentMap(directory);
  if (!map) return text;
  const names = Object.keys(map.documents).sort((a, b) => b.length - a.length);
  if (!names.length) return text;
  const pattern = new RegExp(`(${names.map(escaped).join('|')})(?:#([^\\s)<>\u0060"']+))?`, 'g');
  let result = text.replace(pattern, (whole, name, fragment) => {
    const entry = map.documents[name];
    const target = fragment ? (entry.fragments?.[decodeURIComponent(fragment)] ?? `${entry.anchor}--${fragment}`) : entry.anchor;
    return `${map.consolidatedFile}#${target}`;
  });
  if (sourceName && map.documents[sourceName]) {
    const entry = map.documents[sourceName];
    result = result.replace(/\]\(#([^\s)]+)\)/g, (whole, fragment) => {
      if (fragment === entry.anchor || fragment.startsWith(`${entry.anchor}--`)) return whole;
      return `](#${entry.fragments?.[decodeURIComponent(fragment)] ?? `${entry.anchor}--${fragment}`})`;
    });
  }
  return result;
}

export function renderDocument(name, text, directory = evaluationDirectory, suppliedMap = null) {
  const map = suppliedMap ?? loadDocumentMap(directory);
  const entry = map?.documents[name];
  if (!entry) throw new Error(`Unknown consolidated document: ${name}`);
  const fragments = {};
  const counts = new Map();
  let fence = null;
  const clean = text.replace(/^\uFEFF/, '').replace(/\r\n/g, '\n')
    .replace(new RegExp(`^<a id="${escaped(entry.anchor)}(?:--[^"]*)?"><\\/a>\\n`, 'gm'), '');
  const lines = clean.split('\n').map(line => {
    const marker = /^\s*(`{3,}|~{3,})/.exec(line);
    if (marker) {
      if (!fence) fence = marker[1][0];
      else if (fence === marker[1][0]) fence = null;
      return line;
    }
    const heading = !fence && /^#{1,6}\s+(.+?)(?:\s+#+)?$/.exec(line);
    if (!heading) return line;
    const base = heading[1].toLowerCase().replace(/<[^>]*>/g, '').replace(/[^\p{L}\p{N}_\s-]/gu, '').replace(/\s/g, '-');
    const count = counts.get(base) ?? 0;
    counts.set(base, count + 1);
    const slug = base + (count ? `-${count}` : '');
    fragments[slug] = `${entry.anchor}--${slug}`;
    return `<a id="${fragments[slug]}"></a>\n${line}`;
  });
  const currentMap = { ...map, documents: { ...map.documents, [name]: { ...entry, fragments } } };
  const content = `<a id="${entry.anchor}"></a>\n${rewriteEvaluationLinks(lines.join('\n'), directory, name, currentMap).trimEnd()}\n`;
  return { content, fragments };
}

function section(map, name, fullText) {
  const start = `<!-- evaluation-document:${name}:start -->\n`;
  const end = `<!-- evaluation-document:${name}:end -->`;
  const offset = fullText.indexOf(start);
  const endOffset = fullText.indexOf(end, offset + start.length);
  if (offset < 0 || endOffset < 0 || fullText.indexOf(start, offset + start.length) !== -1
      || fullText.indexOf(end, endOffset + end.length) !== -1) {
    throw new Error(`Missing or duplicate consolidated section: ${name}`);
  }
  const content = fullText.slice(offset + start.length, endOffset);
  if (digest(content) !== map.documents[name].contentSha256) throw new Error(`Consolidated section changed without map update: ${name}`);
  return { start: offset + start.length, end: endOffset, content };
}

export function readEvaluationDocument(file) {
  const directory = path.dirname(file);
  const map = loadDocumentMap(directory);
  const name = path.basename(file);
  if (!map?.documents[name]) return fs.readFileSync(file, 'utf8');
  return section(map, name, fs.readFileSync(path.join(directory, map.consolidatedFile), 'utf8')).content;
}

export function writeEvaluationDocument(file, text) {
  const directory = path.dirname(file);
  const map = loadDocumentMap(directory);
  const name = path.basename(file);
  if (!map?.documents[name]) {
    fs.writeFileSync(file, text, 'utf8');
    return;
  }
  const consolidated = path.join(directory, map.consolidatedFile);
  const fullText = fs.readFileSync(consolidated, 'utf8');
  const previous = section(map, name, fullText);
  const rendered = renderDocument(name, text, directory, map);
  fs.writeFileSync(consolidated, fullText.slice(0, previous.start) + rendered.content + fullText.slice(previous.end), 'utf8');
  map.documents[name].contentSha256 = digest(rendered.content);
  map.documents[name].fragments = rendered.fragments;
  fs.writeFileSync(path.join(directory, mapName), JSON.stringify(map, null, 2) + '\n', 'utf8');
}

export function appendEvaluationDocument(file, text) {
  writeEvaluationDocument(file, readEvaluationDocument(file) + text);
}

export function validateDocumentBundle(directory = evaluationDirectory) {
  const map = loadDocumentMap(directory);
  if (!map) return { documents: 0, archivedOriginals: 0 };
  const archiveBytes = fs.readFileSync(path.join(directory, map.archiveFile));
  if (digest(archiveBytes) !== map.archiveSha256) throw new Error('Evaluation archive checksum mismatch');
  const archive = JSON.parse(gunzipSync(archiveBytes).toString('utf8'));
  const fullText = fs.readFileSync(path.join(directory, map.consolidatedFile), 'utf8');
  for (const [name, entry] of Object.entries(map.documents)) {
    const original = Buffer.from(archive.documents?.[name]?.base64 ?? '', 'base64');
    if (digest(original) !== entry.originalSha256) throw new Error(`Archived original checksum mismatch: ${name}`);
    section(map, name, fullText);
  }
  return { documents: Object.keys(map.documents).length, archivedOriginals: Object.keys(archive.documents).length };
}

export function readHistoricalInventory(backend, batch, directory = evaluationDirectory) {
  const name = `batch-${String(batch).padStart(2, '0')}`;
  const file = path.join(directory, 'evidence', name, 'baseline-inventory.json');
  if (fs.existsSync(file)) return JSON.parse(fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, ''));
  return loadDocumentMap(directory)?.retiredEvidence?.baselineInventories?.[name] ?? null;
}

export function inspectHistoricalArtifacts(records, backend, directory = evaluationDirectory, errorPrefix = 'historical artifact changed: ') {
  const map = loadDocumentMap(directory);
  let archive;
  let unchanged = 0;
  let archivedDocumentsVerified = 0;
  let normalizedTextArtifactsVerified = 0;
  let archivedLineEndingNormalizations = 0;
  let retiredArtifacts = 0;
  const errors = [];
  for (const record of records) {
    const file = path.resolve(backend, record.path);
    if (fs.existsSync(file)) {
      const bytes = fs.readFileSync(file);
      const match = /\.(?:md|jsonl?|txt|ids|ps1|mjs|java|sql)$/.test(file)
        ? matchTextSnapshot(bytes, record.sha256) : { matched: digest(bytes) === record.sha256, normalization: 'NONE' };
      if (!match.matched) errors.push(errorPrefix + record.path);
      else if (match.normalization === 'NONE') unchanged++;
      else normalizedTextArtifactsVerified++;
      continue;
    }
    const retired = map?.retiredEvidence;
    if (retired?.status === 'REMOVED_AT_USER_REQUEST'
        && Object.hasOwn(retired.artifacts ?? {}, record.path.replaceAll('\\', '/'))) {
      retiredArtifacts++;
      continue;
    }
    const name = path.basename(file);
    const entry = path.dirname(file) === path.resolve(directory) && map?.documents[name];
    if (entry) {
      if (!archive) {
        const bytes = fs.readFileSync(path.join(directory, map.archiveFile));
        if (digest(bytes) !== map.archiveSha256) throw new Error('Evaluation archive checksum mismatch');
        archive = JSON.parse(gunzipSync(bytes).toString('utf8'));
      }
      const original = Buffer.from(archive.documents?.[name]?.base64 ?? '', 'base64');
      if (digest(original) !== entry.originalSha256) throw new Error(`Archived original checksum mismatch: ${name}`);
      const match = matchTextSnapshot(original, record.sha256);
      if (match.matched) {
        archivedDocumentsVerified++;
        if (match.normalization !== 'NONE') archivedLineEndingNormalizations++;
        continue;
      }
    }
    errors.push(errorPrefix + record.path);
  }
  return { unchanged, archivedDocumentsVerified, normalizedTextArtifactsVerified, archivedLineEndingNormalizations,
    ...(retiredArtifacts ? { retiredArtifacts } : {}),
    verified: unchanged + archivedDocumentsVerified + normalizedTextArtifactsVerified, errors };
}
