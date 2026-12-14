import test from 'node:test';
import assert from 'node:assert/strict';
import { validateCase, validateBatch5 } from './validate-batch05.mjs';
import { batchValidationFixture } from './batch-validation-fixture.mjs';
import fs from 'node:fs';
import path from 'node:path';
test('requires source-derived semantic expectations and permissions instead of accepting a question alone',()=>{
  const errors=validateCase({caseId:'incomplete',question:'test'});
  assert.ok(errors.includes('Missing requiredPermissions'));
  assert.ok(errors.includes('Missing semantic ideas'));
  assert.ok(errors.includes('Missing code provenance'));
});
test('rejects an unconfirmed mutation rather than silently converting it to a read',()=>{
  const errors=validateCase({expectedTool:'write_tool',expectedDatabaseEffect:'UPDATE',confirmationRequired:false});
  assert.ok(errors.includes('Mutation requires confirmation'));
});
test('checks immutable historical fixtures, separate frozen holdout and public/internal export boundaries',t=>{
  const fixture=batchValidationFixture(t,5,{crlf:true});
  const result=validateBatch5({backendRoot:fixture.root});assert.deepEqual(result.errors,[]);assert.equal(result.baselineQuestions,1104);
  assert.equal(result.mainCases,240);assert.equal(result.holdoutCases,40);assert.equal(result.holdoutFrozen,true);
  assert.equal(result.historicalArtifactsVerified,fixture.records.length);assert.equal(result.historicalHashesUnchanged,true);
});

test('changing a historical source remains a failure rather than refreshing its recorded checksum',t=>{
  const fixture=batchValidationFixture(t,5);
  const file=path.join(fixture.knowledge,'fixture-1-0.md');fs.appendFileSync(file,'\nUnreviewed content.\n');
  const result=validateBatch5({backendRoot:fixture.root});
  assert.ok(result.errors.some(e=>e.startsWith('Historical fixture changed: ')));
  assert.equal(result.historicalHashesUnchanged,false);assert.equal(result.semanticAcceptance,false);
});
