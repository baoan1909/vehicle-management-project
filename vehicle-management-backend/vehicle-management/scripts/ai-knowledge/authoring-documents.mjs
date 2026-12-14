/** Read one explicitly bounded authoring section; no corpus, database or provider writes. */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

export function readAuthoringSection(guide, sectionName) {
  if (!/^[a-zA-Z0-9][a-zA-Z0-9._-]*\.md$/.test(sectionName)) throw new Error('Invalid authoring section name');
  const text = fs.readFileSync(guide, 'utf8').replace(/\r\n/g, '\n');
  const start = `<!-- authoring-document:${sectionName}:start -->\n`;
  const end = `<!-- authoring-document:${sectionName}:end -->`;
  const offset = text.indexOf(start);
  const endOffset = text.indexOf(end, offset + start.length);
  if (offset < 0 || endOffset < offset + start.length
      || text.indexOf(start, offset + start.length) !== -1
      || text.indexOf(end) !== endOffset
      || text.indexOf(end, endOffset + end.length) !== -1) {
    throw new Error(`Missing or duplicate authoring section: ${sectionName}`);
  }
  const content = text.slice(offset + start.length, endOffset);
  if (!content.trim()) throw new Error(`Empty authoring section: ${sectionName}`);
  return content;
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    if (process.argv.length !== 4) throw new Error('Usage: node authoring-documents.mjs <guide> <section-name.md>');
    process.stdout.write(readAuthoringSection(process.argv[2], process.argv[3]));
  } catch (error) {
    process.stderr.write(error.message + '\n');
    process.exitCode = 1;
  }
}
