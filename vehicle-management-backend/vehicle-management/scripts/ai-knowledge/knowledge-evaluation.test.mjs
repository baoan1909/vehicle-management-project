import test from 'node:test';
import assert from 'node:assert/strict';
import { checkCase, validate, combineResumedEvidence, inspectTechnicalEvidence, evaluationInputsMatch } from './knowledge-evaluation.mjs';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { batchValidationFixture } from './batch-validation-fixture.mjs';
import { syncKnowledge } from '../sync-ai-knowledge.mjs';
test('changed probe or fixture bytes cannot inherit evidence from unchanged runtime and main manifest',()=>{
  const directory=fs.mkdtempSync(path.join(os.tmpdir(),'ai-eval-input-'));
  const file=path.join(directory,'generation-probes.jsonl');
  try {
    fs.writeFileSync(file,'{"question":"same","fixture":"before"}\n');
    const cohort={evaluationInputsSha256:{'generation-probes.jsonl':createHash('sha256').update(fs.readFileSync(file)).digest('hex')}};
    assert.equal(evaluationInputsMatch(cohort,directory),true);
    fs.writeFileSync(file,'{"question":"same","fixture":"after"}\n');
    assert.equal(evaluationInputsMatch(cohort,directory),false);
    assert.equal(evaluationInputsMatch({},directory),false);
    assert.equal(evaluationInputsMatch({evaluationInputsSha256:{'../outside.jsonl':'untrusted'}},directory),false);
  } finally { if(fs.existsSync(file))fs.unlinkSync(file);fs.rmdirSync(directory); }
});
test('requires semantic expectations, source provenance and actor scope rather than a question alone',()=>{
  const errors=checkCase({caseId:'sample',question:'ví'});
  assert.ok(errors.includes('missing codeReferences'));assert.ok(errors.includes('missing expectedAccessScope'));
  assert.ok(errors.includes('missing semantic expectations'));
});
test('unconfirmed mutation cannot masquerade as a read fixture',()=>{
  assert.ok(checkCase({expectedTool:'write',expectedDatabaseEffect:'UPDATE',confirmationRequired:false}).includes('unconfirmed mutation'));
});
test('batch6 preserves historical bytes, frozen holdout and sufficient per-topic case coverage',t=>{
  const fixture=batchValidationFixture(t,6,{crlf:true});
  const result=validate(6,{backendRoot:fixture.root});assert.deepEqual(result.errors,[]);assert.equal(result.mainCases,240);assert.equal(result.holdoutCases,40);
  assert.equal(result.documents,5);assert.equal(result.totalDocuments,26);assert.equal(result.historicalArtifactsVerified,fixture.records.length);
  assert.equal(result.historicalArtifactsVerified,result.historicalArtifactsUnchanged+result.historicalArchivedDocumentsVerified+result.historicalNormalizedTextVerified);
  assert.equal(result.historicalArchivedDocumentsVerified,1);assert.equal(result.holdoutHashNormalization,'CRLF_TO_LF');
});
test('batch7 registers six documents while retaining every historical artifact and the frozen holdout',t=>{
  const fixture=batchValidationFixture(t,7,{crlf:true});
  const result=validate(7,{backendRoot:fixture.root});assert.deepEqual(result.errors,[]);assert.equal(result.documents,6);
  assert.equal(result.totalDocuments,32);assert.equal(result.mainCases,240);assert.equal(result.holdoutCases,40);assert.equal(result.historicalArtifactsVerified,fixture.records.length);
  assert.equal(result.historicalArtifactsVerified,result.historicalArtifactsUnchanged+result.historicalArchivedDocumentsVerified+result.historicalNormalizedTextVerified);
  assert.equal(result.holdoutFrozen,true);assert.equal(result.historicalArchivedDocumentsVerified,1);
});

test('real historical content drift remains an error even when current exports and manifest are synchronized',t=>{
  const fixture=batchValidationFixture(t,6);
  const file=path.join(fixture.knowledge,'fixture-1-0.md');fs.appendFileSync(file,'\nChanged business guidance.\n');
  assert.deepEqual(syncKnowledge({phase:fixture.phase,exports:fixture.exports,write:true}).errors,[]);
  const result=validate(6,{backendRoot:fixture.root});
  assert.ok(result.errors.includes('historical artifact changed: '+path.relative(fixture.root,file).replaceAll(path.sep,'/')));
  assert.equal(result.semanticAcceptance,false);assert.equal(result.googleAcceptance,false);
});

test('edited holdout and missing historical inventory cannot become a successful validation',t=>{
  const fixture=batchValidationFixture(t,7,{crlf:true});
  const holdout=path.join(fixture.evaluation,'batch-07-holdout.jsonl');fs.writeFileSync(holdout,fs.readFileSync(holdout,'utf8').replace('Question 7/0','Different question 7/0'));
  fs.unlinkSync(path.join(fixture.evaluation,'evidence/batch-07/baseline-inventory.json'));
  const result=validate(7,{backendRoot:fixture.root});
  assert.ok(result.errors.includes('holdout freeze mismatch'));assert.ok(result.errors.some(e=>e.startsWith('historical inventory missing: ')));
  assert.equal(result.holdoutFrozen,false);
});

test('missing documentation links remain validation failures in an otherwise synchronized fixture',t=>{
  const fixture=batchValidationFixture(t,6);
  fs.writeFileSync(path.join(fixture.evaluation,'broken.md'),'[Missing source](missing-source.sql)\n');
  const result=validate(6,{backendRoot:fixture.root});
  assert.ok(result.errors.some(e=>e.startsWith('Broken local link: ')&&e.includes('missing-source.sql')));
});
test('open effectivity bounds are valid; missing approval and an expired upper bound remain failures',()=>{
  const source={selected_for_context:true,document_id:'approved',access_scope:'PUBLIC',status:'READY',document_version:1,
    reviewed_at:'2026-11-29T00:00:00Z',reviewed_by:'reviewer',effective_from:null,effective_to:null};
  const inspect=entry=>inspectTechnicalEvidence([{caseId:'bounds',observedAt:'2026-11-30T00:00:00Z',retrievalResults:[entry]}]);
  assert.deepEqual(inspect(source).violations,[]);
  assert.equal(inspect({...source,reviewed_by:null}).violations[0].check,'SELECTED_SOURCE_METADATA_INCOMPLETE');
  assert.equal(inspect({...source,effective_to:'2026-11-30T00:00:00Z'}).violations[0].check,'SELECTED_SOURCE_OUTSIDE_EFFECTIVITY');
});
test('a citation to another chunk of the same document is not verified evidence',()=>{
  const result=inspectTechnicalEvidence([{caseId:'chunk',actualEffectivePermissions:[],retrievalResults:[
    {selected_for_context:true,document_id:'doc',chunk_id:'chosen',access_scope:'PUBLIC',status:'READY',document_version:2,
      reviewed_at:'2026-11-29T00:00:00Z',reviewed_by:'reviewer',chunk_access_scope:'PUBLIC',chunk_status:'READY',chunk_document_version:2,source_status:'ACTIVE',source_access_scope:'PUBLIC'}
  ],citationResponse:{data:{citations:[{documentId:'doc',chunkId:'other'}]}}}]);
  assert.deepEqual(result.violations.map(row=>row.check),['CITATION_CHUNK_NOT_IN_SELECTED_RETRIEVAL']);
});
test('ready document cannot hide archived chunks, stale versions or inactive sources',()=>{
  const result=inspectTechnicalEvidence([{caseId:'stale-chunk',retrievalResults:[
    {selected_for_context:true,document_id:'doc',chunk_id:'old',access_scope:'PUBLIC',status:'READY',document_version:2,
      reviewed_at:'2026-11-29T00:00:00Z',reviewed_by:'reviewer',chunk_access_scope:'PUBLIC',chunk_status:'ARCHIVED',chunk_document_version:1,source_status:'INACTIVE',source_access_scope:'PUBLIC'}
  ]}]);
  assert.deepEqual(result.violations.map(row=>row.check),['SELECTED_CHUNK_OR_SOURCE_INELIGIBLE']);
});
test('resume retains only explicitly inherited completed answers from the same corpus, runtime and registry policy',()=>{
  const hashes=Object.fromEntries(['cohort.json','checkpoint.json','transcript.json','approved-model-registry.json'].map(f=>[f,'hash-'+f]));
  const base={cohort:{manifest:'v2',runtime:{router:'r2',prompt:'p1'}},registry:[{configurationId:'old-id',modelId:'m1',priority:10}],artifactHashes:hashes};
  const done=id=>({caseId:id,executionStatus:'COMPLETED_UNGRADED',answerSha256:id});
  const result=combineResumedEvidence([
    {...base,name:'old-corpus',cohort:{manifest:'v1'},transcript:[done('old-only')]},
    {...base,name:'wrong-policy',registry:[{modelId:'m2',priority:10}],transcript:[done('policy-only')]},
    {...base,name:'smoke',transcript:[done('keep'),done('not-inherited'),{caseId:'failed',executionStatus:'FAILED'}]},
    {...base,name:'unrelated-rerun',transcript:[{...done('keep'),answerSha256:'unrelated-answer'}]},
    {...base,name:'continued',parent:'smoke',parentArtifacts:hashes,registry:[{configurationId:'new-id',modelId:'m1',priority:10}],checkpoint:{inheritedCaseIdsCompleted:['keep','old-only','policy-only','failed']},transcript:[done('new')]}
  ]);
  assert.deepEqual(result.map(r=>[r.caseId,r.evidenceCohort]),[['keep','smoke'],['new','continued']]);
  assert.equal(result[0].answerSha256,'keep');
  const tampered={...base,name:'tampered-parent',artifactHashes:{...hashes,'transcript.json':'changed'},transcript:[done('keep')]};
  assert.deepEqual(combineResumedEvidence([tampered,{...base,name:'child',parent:'tampered-parent',parentArtifacts:hashes,checkpoint:{inheritedCaseIdsCompleted:['keep']},transcript:[]}]),[]);
});
test('retrieval readiness alone cannot hide missing approval, excessive scope or unrelated citations',()=>{
  const result=inspectTechnicalEvidence([{caseId:'unreviewed',actualEffectivePermissions:[],retrievalResults:[
    {selected_for_context:true,document_id:'internal',access_scope:'ADMIN',status:'READY',document_version:1}
  ],citationResponse:{data:{citations:[{documentId:'different-source'}]}},unexpectedBusinessMutation:true}]);
  assert.equal(result.selectedRetrievalRows,1);assert.equal(result.citationsChecked,1);
  assert.deepEqual(result.violations.map(r=>r.check),['SELECTED_SOURCE_SCOPE_NOT_IN_FIXTURE_EFFECTIVE_PERMISSIONS','SELECTED_SOURCE_METADATA_INCOMPLETE','CITATION_DOCUMENT_NOT_IN_SELECTED_RETRIEVAL','BUSINESS_DIGEST_CHANGED']);
});
