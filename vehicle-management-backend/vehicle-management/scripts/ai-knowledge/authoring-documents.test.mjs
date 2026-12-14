import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { spawnSync } from 'node:child_process';
import { readAuthoringSection } from './authoring-documents.mjs';

const reader = fileURLToPath(new URL('./authoring-documents.mjs', import.meta.url));
function fixture(t, text) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'authoring-documents-'));
  t.after(() => {
    assert.equal(path.dirname(root), fs.realpathSync(os.tmpdir()));
    assert.ok(path.basename(root).startsWith('authoring-documents-'));
    fs.rmSync(root, { recursive: true, force: true });
  });
  const guide = path.join(root, 'AUTHORING_GUIDE.vi.md');
  fs.writeFileSync(guide, text);
  return { root, guide };
}
const section = (name, content) => `<!-- authoring-document:${name}:start -->\n${content}<!-- authoring-document:${name}:end -->\n`;
const intentBody = '| STATIC_KNOWLEDGE | Guide |\n| PERSONAL_DATA | Own data |\n';
const guideText = '| UNRELATED_INTENT | Must not be accepted |\n'
  + section('intent-routing-matrix.md', intentBody)
  + section('access-scope-and-governance.md', '| ADMIN | Other table |\n');

test('reads only the intent section and retains the same boundaries with CRLF text', t => {
  const f = fixture(t, guideText.replace(/\n/g, '\r\n'));
  assert.equal(readAuthoringSection(f.guide, 'intent-routing-matrix.md'), intentBody);
  assert.ok(!readAuthoringSection(f.guide, 'intent-routing-matrix.md').includes('UNRELATED_INTENT'));
});

test('missing, duplicate or empty section boundaries fail closed', t => {
  const f = fixture(t, guideText);
  assert.throws(() => readAuthoringSection(f.guide, 'unknown.md'), /Missing/);
  fs.appendFileSync(f.guide, section('intent-routing-matrix.md', intentBody));
  assert.throws(() => readAuthoringSection(f.guide, 'intent-routing-matrix.md'), /duplicate/);
  fs.writeFileSync(f.guide, '<!-- authoring-document:intent-routing-matrix.md:start -->\n');
  assert.throws(() => readAuthoringSection(f.guide, 'intent-routing-matrix.md'), /Missing/);
  fs.writeFileSync(f.guide, section('intent-routing-matrix.md', '\n'));
  assert.throws(() => readAuthoringSection(f.guide, 'intent-routing-matrix.md'), /Empty/);
});

test('section identifiers cannot contain paths or delimiter injection', t => {
  const f = fixture(t, guideText);
  for (const name of ['../intent-routing-matrix.md', 'a.md:start -->', 'intent-routing-matrix']) {
    assert.throws(() => readAuthoringSection(f.guide, name), /Invalid/);
  }
});

test('CLI emits only the selected body and returns nonzero without content on failure', t => {
  const f = fixture(t, guideText);
  const ok = spawnSync(process.execPath, [reader, f.guide, 'intent-routing-matrix.md'], { encoding: 'utf8' });
  assert.equal(ok.status, 0); assert.equal(ok.stdout, intentBody);
  const missing = spawnSync(process.execPath, [reader, f.guide, 'missing.md'], { encoding: 'utf8' });
  assert.notEqual(missing.status, 0); assert.equal(missing.stdout, ''); assert.match(missing.stderr, /Missing/);
});

test('the actual PowerShell reader block cannot accept intent rows from other guide sections', t => {
  const f = fixture(t, guideText);
  const pwsh = spawnSync('pwsh', ['-NoLogo', '-NoProfile', '-Command', '$PSVersionTable.PSVersion.ToString()'], { encoding: 'utf8' });
  if (pwsh.error?.code === 'ENOENT') { t.skip('PowerShell is unavailable on this host'); return; }
  assert.equal(pwsh.status, 0);
  const validator = fs.readFileSync(new URL('../../docs/ai-knowledge/phase-0/authoring/evaluation/validate-phase0.ps1', import.meta.url), 'utf8').replace(/\r\n/g, '\n');
  const block = validator.split('# authoring-intent-reader:start\n')[1]?.split('# authoring-intent-reader:end')[0];
  assert.ok(block);
  const quote = value => "'" + value.replaceAll("'", "''") + "'";
  const script = path.join(f.root, 'read-intents.ps1');
  fs.writeFileSync(script, `$ErrorActionPreference='Stop'\n$NodeExecutable=${quote(process.execPath)}\n$intentReader=${quote(reader)}\n$intentPath=${quote(f.guide)}\n${block}\n@($intentSet | Sort-Object) | ConvertTo-Json -Compress\n`);
  const result = spawnSync('pwsh', ['-NoLogo', '-NoProfile', '-NonInteractive', '-File', script], { encoding: 'utf8' });
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(JSON.parse(result.stdout), ['PERSONAL_DATA', 'STATIC_KNOWLEDGE']);
});
