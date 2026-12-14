/** Isolated validator inputs. Does not copy or rewrite the repository's evolving AI corpus. */
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { gzipSync } from 'node:zlib';
import { syncKnowledge } from '../sync-ai-knowledge.mjs';
import { renderDocument } from './evaluation-documents.mjs';

const sha = bytes => createHash('sha256').update(bytes).digest('hex');
const label = batch => `batch-${String(batch).padStart(2, '0')}`;
const batch5Slugs = ['partner-registration-and-organization', 'partner-organization-administration',
  'partner-employees-roles-and-permissions', 'parking-structure-and-layout', 'partner-operational-catalogs'];
const topicSets = {
  5: ['REGISTRATION', 'WORKFORCE', 'TOPOLOGY', 'CATALOG'],
  6: ['DEVICES', 'SHIFTS', 'PLATFORM_FEES', 'WALLETS'],
  7: ['REPORTS_DASHBOARD', 'NOTIFICATIONS', 'REVIEWS_FEEDBACK', 'AI_ADMINISTRATION']
};

export function batchValidationFixture(t, lastBatch, { crlf = false } = {}) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'batch-validation-'));
  t.after(() => {
    assert.equal(path.dirname(root), fs.realpathSync(os.tmpdir()));
    assert.ok(path.basename(root).startsWith('batch-validation-'));
    fs.rmSync(root, { recursive: true, force: true });
  });
  const phase = path.join(root, 'docs/ai-knowledge/phase-0/authoring');
  const exports = path.join(root, 'docs/ai-knowledge/phase-0/knowledge');
  const knowledge = path.join(phase, 'knowledge');
  const evaluation = path.join(phase, 'evaluation');
  fs.mkdirSync(knowledge, { recursive: true });
  fs.mkdirSync(evaluation);
  fs.mkdirSync(path.join(root, 'src'));
  fs.writeFileSync(path.join(root, 'src/fixture.java'), '// Source provenance fixture\n');
  const writeJson = (file, value) => fs.writeFileSync(path.join(evaluation, file), JSON.stringify(value, null, 2) + '\n');
  const writeRows = (file, rows, lineEnding = '\n') => fs.writeFileSync(path.join(evaluation, file), rows.map(x => JSON.stringify(x)).join(lineEnding) + lineEnding);
  writeRows('golden-questions.jsonl', Array.from({ length: 120 }, (_, i) => ({ caseId: `BASE-${i}` })));
  writeRows('additional-evaluation.jsonl', Array.from({ length: 24 }, (_, i) => ({ caseId: `ADDITIONAL-${i}` })));
  const config = { schemaVersion: 1, baselineDatasets: [{ file: 'golden-questions.jsonl', kind: 'baseline', expectedCount: 120 }], batches: [] };
  const makeCase = (batch, scenario, variant, slug, topic, holdout = false) => ({
    caseId: `${label(batch)}-${holdout ? 'H' : 'S'}${scenario}-${variant}`,
    scenarioId: `${label(batch)}-${holdout ? 'H' : 'S'}${scenario}`, topic, documentSlug: slug,
    question: `Question ${batch}/${scenario}/${variant}/${holdout}`, variantType: 'accented', actor: slug === batch5Slugs[0] ? 'GUEST' : 'EMPLOYEE',
    requiredPermissions: slug === batch5Slugs[0] ? [] : ['READ_FIXTURE'], expectedAccessScope: slug === batch5Slugs[0] ? 'PUBLIC' : 'EMPLOYEE', expectedIntent: 'STATIC_KNOWLEDGE',
    expectedAnswerMode: 'GROUNDED_KNOWLEDGE', referenceAnswer: 'Read the reviewed source.', requiredIdeas: ['Reviewed guidance'],
    conditions: [], exceptions: [], forbiddenBehavior: ['Disclose private data'], expectedTool: null, context: [],
    codeReferences: [{ path: 'src/fixture.java' }], clarificationCriteria: [], refusalCriteria: [], handoffCriteria: [],
    expectedDatabaseEffect: 'NONE', confirmationRequired: false, split: 'regression'
  });
  for (let batch = 1; batch <= lastBatch; batch++) {
    const count = batch <= 4 ? 4 : batch === 7 ? 6 : 5;
    const slugs = batch === 5 ? batch5Slugs : Array.from({ length: count }, (_, i) => `fixture-${batch}-${i}`);
    for (const slug of slugs) {
      const scope = slug === batch5Slugs[0] ? 'PUBLIC' : 'EMPLOYEE';
      const header = { title: `Fixture ${slug}`, slug, language: 'vi', documentVersion: '1.0.0', status: 'DRAFT', accessScope: scope,
        ownerPermission: 'READ_FIXTURE', sourceOfTruth: 'src/fixture.java', effectiveFrom: '2026-01-01', reviewAt: '2026-12-01', lastVerifiedAt: '2026-12-01' };
      fs.writeFileSync(path.join(knowledge, `${slug}.md`), '---\n' + Object.entries(header).map(([k, v]) => `${k}: ${v}`).join('\n') + '\n---\n\nReviewed public-safe fixture guidance.\n');
    }
    const scenarioCount = batch === 4 ? 44 : 40;
    const topics = topicSets[batch] ?? ['TOPIC_A', 'TOPIC_B', 'TOPIC_C', 'TOPIC_D'];
    const scenarios = [], rows = [];
    for (let scenario = 0; scenario < scenarioCount; scenario++) {
      const group = Array.from({ length: 6 }, (_, v) => makeCase(batch, scenario, v, slugs[scenario % slugs.length], topics[Math.floor(scenario / (scenarioCount / 4))]));
      rows.push(...group);
      scenarios.push({ scenarioId: group[0].scenarioId, documentSlug: group[0].documentSlug, expectedIntent: 'STATIC_KNOWLEDGE', questions: group.map(x => x.question) });
    }
    const entry = { batch, documentSlugs: slugs, dataset: `${label(batch)}-questions.jsonl`, scenarios: `${label(batch)}-scenarios.json`, scenarioCount, variantsPerScenario: 6 };
    if (batch >= 5) {
      entry.holdout = `${label(batch)}-holdout.jsonl`; entry.holdoutExpectedCount = 40;
      const holdout = Array.from({ length: 40 }, (_, i) => makeCase(batch, i, 0, slugs[i % slugs.length], topics[Math.floor(i / 10)], true));
      writeRows(entry.holdout, holdout, crlf ? '\r\n' : '\n');
      const normalized = fs.readFileSync(path.join(evaluation, entry.holdout), 'utf8').replace(/\r\n/g, '\n');
      writeJson(`${label(batch)}-holdout-freeze.json`, { sha256: sha(normalized), expectedCount: 40 });
    }
    writeRows(entry.dataset, rows);
    writeJson(entry.scenarios, scenarios);
    config.batches.push(entry);
  }
  fs.writeFileSync(path.join(phase, 'knowledge-batches.json'), JSON.stringify(config));
  assert.deepEqual(syncKnowledge({ phase, exports, write: true }).errors, []);
  const previous = config.batches.filter(x => x.batch < lastBatch);
  const historicalPaths = previous.flatMap(x => x.documentSlugs.flatMap(slug => [path.join(knowledge, `${slug}.md`), path.join(exports, `${slug}.md`)]));
  historicalPaths.push(path.join(evaluation, 'golden-questions.jsonl'), ...previous.map(x => path.join(evaluation, x.dataset)), path.join(evaluation, 'additional-evaluation.jsonl'));
  const records = historicalPaths.map(file => ({ path: path.relative(root, file).replaceAll(path.sep, '/'), sha256: sha(fs.readFileSync(file)) }));
  if (lastBatch >= 6) {
    const name = 'historical-report.md', original = Buffer.from('# Historical report\n\nOriginal observation.\n');
    const archive = gzipSync(JSON.stringify({ documents: { [name]: { base64: original.toString('base64') } } }));
    const map = { schemaVersion: 1, consolidatedFile: 'EVALUATION.vi.md', archiveFile: 'evaluation-history.json.gz', archiveSha256: sha(archive),
      documents: { [name]: { anchor: 'historical-report', originalSha256: sha(original), contentSha256: '0'.repeat(64), fragments: {} } } };
    const rendered = renderDocument(name, original.toString('utf8'), evaluation, map);
    map.documents[name].contentSha256 = sha(rendered.content); map.documents[name].fragments = rendered.fragments;
    writeJson('evaluation-document-map.json', map);
    fs.writeFileSync(path.join(evaluation, map.archiveFile), archive);
    fs.writeFileSync(path.join(evaluation, map.consolidatedFile), `<!-- evaluation-document:${name}:start -->\n${rendered.content}<!-- evaluation-document:${name}:end -->\n`);
    records.push({ path: path.relative(root, path.join(evaluation, name)).replaceAll(path.sep, '/'), sha256: sha(original) });
  }
  fs.mkdirSync(path.join(evaluation, 'evidence', label(lastBatch)), { recursive: true });
  writeJson(`evidence/${label(lastBatch)}/baseline-inventory.json`, { documents: previous.reduce((n, x) => n + x.documentSlugs.length, 0), baselineAndBatches1To4: 1104, files: records });
  return { root, phase, exports, knowledge, evaluation, config, records, writeJson, writeRows };
}
