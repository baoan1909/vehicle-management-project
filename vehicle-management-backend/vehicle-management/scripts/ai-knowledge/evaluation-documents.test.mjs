import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { gzipSync } from 'node:zlib';
import {
  loadDocumentMap, renderDocument, rewriteEvaluationLinks, readEvaluationDocument, matchTextSnapshot,
  writeEvaluationDocument, appendEvaluationDocument, validateDocumentBundle, inspectHistoricalArtifacts, readHistoricalInventory
} from './evaluation-documents.mjs';

const sha = bytes => createHash('sha256').update(bytes).digest('hex');
function fixture(t) {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'evaluation-documents-'));
  t.after(() => {
    assert.equal(path.dirname(directory), fs.realpathSync(os.tmpdir()));
    assert.ok(path.basename(directory).startsWith('evaluation-documents-'));
    fs.rmSync(directory, { recursive: true, force: true });
  });
  const originals = {
    'batch-01-report.md': Buffer.from('# First report\r\n\r\n## Findings\r\n\r\nOriginal finding.\r\n'),
    'batch-02-review.md': Buffer.from('# Independent review\n\n## Findings\n\nIndependent finding.\n')
  };
  const archive = { documents: Object.fromEntries(Object.entries(originals).map(([name, data]) => [name, { base64: data.toString('base64') }])) };
  const bytes = gzipSync(JSON.stringify(archive));
  const map = {
    schemaVersion: 1, consolidatedFile: 'EVALUATION.vi.md', archiveFile: 'evaluation-history.json.gz', archiveSha256: sha(bytes),
    documents: Object.fromEntries(Object.entries(originals).map(([name, data]) => [name, {
      anchor: name.replace('.md', ''), originalSha256: sha(data), contentSha256: '0'.repeat(64), fragments: {}
    }]))
  };
  let full = '# Consolidated reports\n\n';
  for (const [name, data] of Object.entries(originals)) {
    const rendered = renderDocument(name, data.toString('utf8'), directory, map);
    map.documents[name].fragments = rendered.fragments;
    map.documents[name].contentSha256 = sha(rendered.content);
    full += `<!-- evaluation-document:${name}:start -->\n${rendered.content}<!-- evaluation-document:${name}:end -->\n\n`;
  }
  fs.writeFileSync(path.join(directory, map.archiveFile), bytes);
  fs.writeFileSync(path.join(directory, map.consolidatedFile), full);
  const save = () => fs.writeFileSync(path.join(directory, 'evaluation-document-map.json'), JSON.stringify(map));
  save();
  return { directory, map, originals, save };
}

test('historical checks verify exact archived CRLF bytes without calling the migrated file unchanged', t => {
  const f = fixture(t);
  const records = Object.entries(f.originals).map(([name, bytes]) => ({ path: name, sha256: sha(bytes) }));
  const result = inspectHistoricalArtifacts(records, f.directory, f.directory);
  assert.deepEqual(result, { unchanged: 0, archivedDocumentsVerified: 2, normalizedTextArtifactsVerified: 0, archivedLineEndingNormalizations: 0, verified: 2, errors: [] });
  assert.deepEqual(validateDocumentBundle(f.directory), { documents: 2, archivedOriginals: 2 });
});

test('missing unrelated files and a stale historical hash cannot inherit a document migration', t => {
  const f = fixture(t);
  const result = inspectHistoricalArtifacts([
    { path: 'missing.json', sha256: '0'.repeat(64) },
    { path: '../batch-01-report.md', sha256: sha(f.originals['batch-01-report.md']) },
    { path: 'batch-01-report.md', sha256: 'f'.repeat(64) }
  ], f.directory, f.directory);
  assert.equal(result.verified, 0);
  assert.equal(result.errors.length, 3);
  const mapFile = path.join(f.directory, 'evaluation-document-map.json');
  const map = loadDocumentMap(f.directory);
  const records = [{ path: 'retired.json', sha256: sha('original') }];
  map.retiredEvidence = { status: 'REMOVED_AT_USER_REQUEST', artifacts: { 'retired.json': sha('original') },
    baselineInventories: { 'batch-07': { files: records } } };
  fs.writeFileSync(mapFile, JSON.stringify(map));
  assert.deepEqual(readHistoricalInventory(f.directory, 7, f.directory).files, records);
  const retired = inspectHistoricalArtifacts([...records, { path: 'unlisted.json', sha256: sha('missing') }], f.directory, f.directory);
  assert.equal(retired.retiredArtifacts, 1);
  assert.equal(retired.verified, 0);
  assert.equal(retired.errors.length, 1);
  fs.writeFileSync(path.join(f.directory, 'retired.json'), 'tampered');
  const tampered = inspectHistoricalArtifacts(records, f.directory, f.directory);
  assert.equal(tampered.verified, 0);
  assert.equal(tampered.errors.length, 1);
});

test('corrupt compressed history fails verification rather than skipping historical checks', t => {
  const f = fixture(t);
  fs.appendFileSync(path.join(f.directory, f.map.archiveFile), 'corruption');
  assert.throws(() => validateDocumentBundle(f.directory), /archive checksum/);
  assert.throws(() => inspectHistoricalArtifacts([{ path: 'batch-01-report.md', sha256: sha(f.originals['batch-01-report.md']) }], f.directory, f.directory), /archive checksum/);
});

test('a recreated old file with changed bytes cannot be hidden by its archived original', t => {
  const f = fixture(t);
  fs.writeFileSync(path.join(f.directory, 'batch-01-report.md'), 'unreviewed replacement');
  const result = inspectHistoricalArtifacts([{ path: 'batch-01-report.md', sha256: sha(f.originals['batch-01-report.md']) }], f.directory, f.directory);
  assert.equal(result.verified, 0);
  assert.equal(result.errors.length, 1);
});

test('writers update one section and anchors without recreating old files or changing other cohorts', t => {
  const f = fixture(t);
  const first = path.join(f.directory, 'batch-01-report.md');
  const second = path.join(f.directory, 'batch-02-review.md');
  const originalSecond = readEvaluationDocument(second);
  const archiveHash = sha(fs.readFileSync(path.join(f.directory, f.map.archiveFile)));
  writeEvaluationDocument(first, '# First report\n\n## Findings\n\nNew observation.\n');
  appendEvaluationDocument(first, '\n[Other cohort](batch-02-review.md#findings)\n');
  const output = readEvaluationDocument(first);
  assert.match(output, /New observation/);
  assert.match(output, /EVALUATION\.vi\.md#batch-02-review--findings/);
  assert.equal((output.match(/id="batch-01-report--findings"/g) ?? []).length, 1);
  assert.equal(readEvaluationDocument(second), originalSecond);
  assert.equal(fs.existsSync(first), false);
  assert.equal(sha(fs.readFileSync(path.join(f.directory, f.map.archiveFile))), archiveHash);
  assert.equal(validateDocumentBundle(f.directory).documents, 2);
});

test('relative and same-document fragment links resolve to explicit namespaced anchors', t => {
  const f = fixture(t);
  const output = rewriteEvaluationLinks('[Other](../evaluation/batch-02-review.md#findings) [Here](#findings)', f.directory, 'batch-01-report.md');
  assert.equal(output, '[Other](../evaluation/EVALUATION.vi.md#batch-02-review--findings) [Here](#batch-01-report--findings)');
});

test('changed or duplicate section boundaries fail before a report is overwritten', t => {
  const f = fixture(t);
  const file = path.join(f.directory, f.map.consolidatedFile);
  fs.appendFileSync(file, '<!-- evaluation-document:batch-01-report.md:start -->\n');
  const before = fs.readFileSync(file);
  assert.throws(() => writeEvaluationDocument(path.join(f.directory, 'batch-01-report.md'), 'replacement'), /duplicate/);
  assert.deepEqual(fs.readFileSync(file), before);
});

test('invalid mapping filenames cannot point archive lookup outside evaluation', t => {
  const f = fixture(t);
  f.map.documents['../escape.md'] = f.map.documents['batch-01-report.md'];
  f.save();
  assert.throws(() => loadDocumentMap(f.directory), /Invalid evaluation document entry/);
});

test('unmigrated fixture directories retain normal document read and write behavior', t => {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'evaluation-documents-'));
  t.after(() => {
    assert.equal(path.dirname(directory), fs.realpathSync(os.tmpdir()));
    assert.ok(path.basename(directory).startsWith('evaluation-documents-'));
    fs.rmSync(directory, { recursive: true, force: true });
  });
  const file = path.join(directory, 'ordinary.md');
  writeEvaluationDocument(file, '# Normal\n');
  appendEvaluationDocument(file, 'Body\n');
  assert.equal(readEvaluationDocument(file), '# Normal\nBody\n');
});

test('line-ending conversion must reproduce the recorded hash and cannot hide content or BOM changes', () => {
  const expected = sha(Buffer.from('first\nsecond\n'));
  assert.deepEqual(matchTextSnapshot(Buffer.from('first\r\nsecond\r\n'), expected), { matched: true, normalization: 'CRLF_TO_LF' });
  assert.equal(matchTextSnapshot(Buffer.from('first\r\nchanged\r\n'), expected).matched, false);
  assert.equal(matchTextSnapshot(Buffer.from('\uFEFFfirst\r\nsecond\r\n'), expected).matched, false);
});

test('historical text with Git line endings is reported separately from unchanged bytes', t => {
  const f = fixture(t);
  fs.writeFileSync(path.join(f.directory, 'snapshot.jsonl'), '{"case":"one"}\r\n');
  const result = inspectHistoricalArtifacts([{ path: 'snapshot.jsonl', sha256: sha(Buffer.from('{"case":"one"}\n')) }], f.directory, f.directory);
  assert.equal(result.unchanged, 0);
  assert.equal(result.normalizedTextArtifactsVerified, 1);
  assert.equal(result.verified, 1);
  assert.deepEqual(result.errors, []);
});
