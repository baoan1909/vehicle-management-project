/** Reusable integrity and evidence inventory. Never calls a provider or awards semantic PASS. */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createHash } from 'node:crypto';
import { syncKnowledge, metadata } from '../sync-ai-knowledge.mjs';
import { renderKnowledgeReport } from './knowledge-report.mjs';
import { inspectHistoricalArtifacts, matchTextSnapshot, readEvaluationDocument, writeEvaluationDocument, appendEvaluationDocument, readHistoricalInventory } from './evaluation-documents.mjs';
const backend=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../..');
const authoring=path.join(backend,'docs/ai-knowledge/phase-0/authoring'),evaluation=path.join(authoring,'evaluation');
const json=f=>JSON.parse(fs.readFileSync(f,'utf8').replace(/^\uFEFF/,''));
const rows=f=>fs.readFileSync(f,'utf8').trim().split(/\r?\n/).filter(Boolean).map(JSON.parse);
const sha=b=>createHash('sha256').update(b).digest('hex');
const label=b=>`batch-${String(b).padStart(2,'0')}`;
const write=(f,v)=>fs.writeFileSync(f,JSON.stringify(v,null,2)+'\n');
const classFiles=directory=>fs.existsSync(directory)?fs.readdirSync(directory,{withFileTypes:true}).flatMap(entry=>entry.isDirectory()?classFiles(path.join(directory,entry.name)):entry.name.endsWith('.class')?[path.join(directory,entry.name)]:[]):[];
function runtimeMatches(cohort){
  const expected=cohort?.runtimeSha256;if(!expected||!Object.keys(expected).length)return false;
  const classes=[...classFiles(path.join(backend,'target/classes')),...classFiles(path.join(backend,'target/test-classes'))];
  return Object.entries(expected).every(([name,hash])=>{
    const matches=classes.filter(file=>path.basename(file)===name+'.class');
    return matches.length===1&&sha(fs.readFileSync(matches[0]))===hash;
  });
}
export function evaluationInputsMatch(cohort,directory=evaluation){
  const expected=cohort?.evaluationInputsSha256;
  if(!expected||Array.isArray(expected)||typeof expected!=='object'||!Object.keys(expected).length)return false;
  return Object.entries(expected).every(([name,hash])=>{
    if(!/^[A-Za-z0-9][A-Za-z0-9._-]*\.jsonl$/.test(name)||path.basename(name)!==name)return false;
    const file=path.join(directory,name);
    return fs.existsSync(file)&&fs.statSync(file).isFile()&&sha(fs.readFileSync(file))===hash;
  });
}
export function checkCase(r){
  const fields=['caseId','scenarioId','topic','documentSlug','question','variantType','actor','requiredPermissions','expectedAccessScope','expectedIntent','expectedAnswerMode','referenceAnswer','requiredIdeas','conditions','exceptions','forbiddenBehavior','expectedTool','context','codeReferences','clarificationCriteria','refusalCriteria','handoffCriteria'];
  const errors=fields.filter(k=>!Object.hasOwn(r,k)).map(k=>'missing '+k);
  const denied = r.expectedChatHttpStatus === 403 && r.fixtureRequirements?.actor?.accountStatus === 'DISABLED';
  if(!Array.isArray(r.requiredIdeas)||(!r.requiredIdeas.length&&!denied))errors.push('missing semantic expectations');
  if(r.expectedTool&&r.expectedDatabaseEffect!=='NONE'&&!r.confirmationRequired)errors.push('unconfirmed mutation');
  return errors;
}
export function validate(batch=6,{backendRoot=backend}={}){
  const repository=path.resolve(backendRoot),authoring=path.join(repository,'docs/ai-knowledge/phase-0/authoring'),evaluation=path.join(authoring,'evaluation');
  const sync=syncKnowledge({phase:authoring,exports:path.join(repository,'docs/ai-knowledge/phase-0/knowledge')});
  const config=json(path.join(authoring,'knowledge-batches.json')).batches.find(b=>b.batch===batch);
  if(!config)return{errors:['batch not registered']};
  const errors=[...sync.errors],main=rows(path.join(evaluation,config.dataset)),holdout=rows(path.join(evaluation,config.holdout));
  const freeze=json(path.join(evaluation,label(batch)+'-holdout-freeze.json'));
  const holdoutHash=matchTextSnapshot(fs.readFileSync(path.join(evaluation,config.holdout)),freeze.sha256??freeze.holdoutSha256??freeze.datasetSha256);
  if(!holdoutHash.matched)errors.push('holdout freeze mismatch');
  if(main.length!==config.scenarioCount*config.variantsPerScenario||holdout.length!==config.holdoutExpectedCount)errors.push('cohort count mismatch');
  if(new Set([...main,...holdout].map(r=>r.caseId)).size!==main.length+holdout.length)errors.push('duplicate case IDs');
  const byTopic=Object.fromEntries([...new Set(main.map(r=>r.topic))].map(t=>[t,main.filter(r=>r.topic===t).length]));
  if(Object.keys(byTopic).length!==4||Object.values(byTopic).some(n=>n<60))errors.push('need 60 cases per topic');
  for(const row of main){errors.push(...checkCase(row).map(e=>`${row.caseId}: ${e}`));for(const ref of row.codeReferences??[])if(!fs.existsSync(path.join(repository,ref.path)))errors.push('missing code '+ref.path);}
  for(const slug of config.documentSlugs){
    const source=fs.readFileSync(path.join(authoring,'knowledge',slug+'.md'),'utf8'),meta=metadata(source).values;
    for(const key of ['title','slug','language','documentVersion','status','accessScope','ownerPermission','sourceOfTruth','effectiveFrom','reviewAt','lastVerifiedAt'])if(!Object.hasOwn(meta,key))errors.push(`${slug}: missing ${key}`);
    if(meta.status!=='DRAFT')errors.push(slug+': unauthorized publication');
    const exported=fs.readFileSync(path.join(repository,'docs/ai-knowledge/phase-0/knowledge',slug+'.md'),'utf8');
    if(/B\d+-(?:H-|[A-Z]{3}\d)|caseId|referenceAnswer/.test(exported))errors.push(slug+': test data in runtime source');
  }
  const original=path.join(evaluation,'evidence',label(batch),'baseline-inventory.json');
  const inventory=readHistoricalInventory(repository,batch,evaluation);
  if(!inventory)errors.push('historical inventory missing: '+path.relative(repository,original));
  const historical=inspectHistoricalArtifacts(inventory?.files??[],repository,evaluation);
  errors.push(...historical.errors);
  return{batch,documents:config.documentSlugs.length,totalDocuments:sync.knowledgeDocuments,mainCases:main.length,holdoutCases:holdout.length,byTopic,historicalArtifactsUnchanged:historical.unchanged,historicalArtifactsRetired:historical.retiredArtifacts??0,historicalSnapshotComplete:historical.errors.length===0&&(historical.retiredArtifacts??0)===0,historicalArchivedDocumentsVerified:historical.archivedDocumentsVerified,historicalNormalizedTextVerified:historical.normalizedTextArtifactsVerified,historicalArchivedLineEndingNormalizations:historical.archivedLineEndingNormalizations,historicalArtifactsVerified:historical.verified,holdoutFrozen:holdoutHash.matched,holdoutHashNormalization:holdoutHash.normalization,semanticAcceptance:false,googleAcceptance:false,errors};
}
const percentile=(ns,q)=>ns.length?[...ns].sort((a,b)=>a-b)[Math.min(ns.length-1,Math.ceil(q*ns.length)-1)]:null;
const canonical=value=>JSON.stringify(value,(_,v)=>v&&typeof v==='object'&&!Array.isArray(v)?Object.fromEntries(Object.entries(v).sort(([a],[b])=>a.localeCompare(b))):v);
const registryPolicy=rows=>rows.map(({configurationId,...policy})=>policy);
export function inspectTechnicalEvidence(records){
  const violations=[];let selected=0,citations=0;
  for(const r of records){
    const permissions=new Set(r.actualEffectivePermissions??[]),scopes=new Set(['PUBLIC']);
    if(permissions.has('AI_KNOWLEDGE_READ_ALL'))['ADMIN','EMPLOYEE','CUSTOMER'].forEach(s=>scopes.add(s));
    else for(const scope of ['EMPLOYEE','CUSTOMER'])if(permissions.has('AI_KNOWLEDGE_READ_'+scope))scopes.add(scope);
    const retrieved=(r.retrievalResults??[]).filter(x=>x.selected_for_context);
    for(const source of retrieved){selected++;
      if(!scopes.has(source.access_scope))violations.push({caseId:r.caseId,check:'SELECTED_SOURCE_SCOPE_NOT_IN_FIXTURE_EFFECTIVE_PERMISSIONS',documentId:source.document_id});
      if(source.status!=='READY'||!source.reviewed_at||!(source.document_version>0)
          || (Object.hasOwn(source,'reviewed_by')&&!source.reviewed_by))violations.push({caseId:r.caseId,check:'SELECTED_SOURCE_METADATA_INCOMPLETE',documentId:source.document_id});
      if(Object.hasOwn(source,'source_status')&&(source.source_status!=='ACTIVE'||source.chunk_status!=='READY'
          ||source.chunk_document_version!==source.document_version||!scopes.has(source.source_access_scope)||!scopes.has(source.chunk_access_scope)))
        violations.push({caseId:r.caseId,check:'SELECTED_CHUNK_OR_SOURCE_INELIGIBLE',documentId:source.document_id,chunkId:source.chunk_id});
      const at = Date.parse(r.observedAt ?? '');
      if(Number.isFinite(at) && ((source.effective_from && Date.parse(source.effective_from)>at)
          || (source.effective_to && Date.parse(source.effective_to)<=at)))violations.push({caseId:r.caseId,check:'SELECTED_SOURCE_OUTSIDE_EFFECTIVITY',documentId:source.document_id});
    }
    for(const citation of r.citationResponse?.data?.citations??[]){citations++;
      if(!retrieved.some(x=>x.document_id===citation.documentId))violations.push({caseId:r.caseId,check:'CITATION_DOCUMENT_NOT_IN_SELECTED_RETRIEVAL',documentId:citation.documentId});
      if(retrieved.some(x=>x.chunk_id)&&!retrieved.some(x=>x.document_id===citation.documentId&&x.chunk_id===citation.chunkId))
        violations.push({caseId:r.caseId,check:'CITATION_CHUNK_NOT_IN_SELECTED_RETRIEVAL',documentId:citation.documentId,chunkId:citation.chunkId});
    }
    if(r.unexpectedBusinessMutation===true)violations.push({caseId:r.caseId,check:'BUSINESS_DIGEST_CHANGED'});
  }
  return{schemaVersion:3,kind:'MECHANICAL_EVIDENCE_CHECK_NOT_SEMANTIC_OR_AUTHORIZATION_ACCEPTANCE',cases:records.length,selectedRetrievalRows:selected,citationsChecked:citations,violations,
    limits:['Null effectivity bounds are valid open bounds. Temporal checks require observedAt. reviewed_by absent in historical telemetry is UNKNOWN, not evidence of approval.','Checks fixture effective knowledge-read scopes, review metadata and citation identity; does not prove source meaning or business authorization.','Business comparison uses MD5 table digests on a fixed allowlist, despite historical Sha256 field names.','No semantic PASS or full privacy/permission acceptance is awarded.']};
}
export function combineResumedEvidence(snapshots){
  const current=snapshots.at(-1);if(!current)return[];
  const inherited=new Set(current.checkpoint?.inheritedCaseIdsCompleted??[]),combined=new Map();
  const parentIndex=snapshots.findIndex(s=>s.name===current.parent),parent=snapshots[parentIndex];
  const parentFiles=['cohort.json','checkpoint.json','transcript.json','approved-model-registry.json'];
  const parentIntact=parent&&parentFiles.every(f=>current.parentArtifacts?.[f]&&current.parentArtifacts[f]===parent.artifactHashes?.[f]);
  if(parentIntact&&parentIndex>=0&&parentIndex<snapshots.length-1&&current.cohort&&current.registry&&parent.cohort&&parent.registry
      &&canonical(parent.cohort)===canonical(current.cohort)&&canonical(registryPolicy(parent.registry))===canonical(registryPolicy(current.registry))){
    for(const row of combineResumedEvidence(snapshots.slice(0,parentIndex+1)))if(inherited.has(row.caseId)&&row.executionStatus==='COMPLETED_UNGRADED')combined.set(row.caseId,row);
  }
  for(const row of current.transcript??[])combined.set(row.caseId,{...row,evidenceCohort:current.name});
  return[...combined.values()];
}
export function summarize(batch=6){
  const tag=label(batch),output=path.join(evaluation,'evidence',tag),root=path.join(backend,'target/ai-knowledge-live');fs.mkdirSync(output,{recursive:true});
  const dirs=fs.existsSync(root)?fs.readdirSync(root).filter(n=>n.startsWith(tag+'-')).sort():[];let latest=[];const runs=[],snapshots=[];
  for(const name of dirs){
    const from=path.join(root,name),to=path.join(output,name),data=batch>=7?from:to;fs.mkdirSync(to,{recursive:true});const files=[];
    for(const f of ['cohort.json','checkpoint.json','transcript.json','ingestion.json','wire-attempts.json','vector-cache-reuse.json','approved-model-registry.json','registry-import-provenance.json','resume-provenance.json','catalog-preflight.json','model-catalog.json','credential-diagnostics.json','credential-failures.json','api-security-checks.json','customer-scope-check.json','index-active.json','index-duplicate-check.json'])if(fs.existsSync(path.join(from,f))){
      const text=fs.readFileSync(path.join(from,f),'utf8').replace(/AIza[0-9A-Za-z_-]{20,}/g,'[REDACTED]');const large=batch>=7&&['transcript.json','ingestion.json','wire-attempts.json','vector-cache-reuse.json','model-catalog.json'].includes(f);if(!large)fs.writeFileSync(path.join(to,f),text);files.push({file:f,sha256:sha(Buffer.from(text)),copied:!large,...(large?{privateArtifactPath:path.relative(backend,path.join(from,f)).replaceAll(path.sep,'/')}:{})});
    }
    if(batch>=7)for(const artifact of fs.readdirSync(from).filter(file=>/^(?:provider-generation-\d+|ingestion-preview-[0-9a-f-]+)\.json$/.test(file)))files.push({privateArtifactPath:path.relative(backend,path.join(from,artifact)).replaceAll(path.sep,'/'),sha256:sha(fs.readFileSync(path.join(from,artifact))),copied:false});
    const checkpoint=fs.existsSync(path.join(data,'checkpoint.json'))?json(path.join(data,'checkpoint.json')):{};
    const wire=fs.existsSync(path.join(data,'wire-attempts.json'))?json(path.join(data,'wire-attempts.json')):[];
    latest=fs.existsSync(path.join(data,'transcript.json'))?json(path.join(data,'transcript.json')):[];
    const resume=fs.existsSync(path.join(data,'resume-provenance.json'))?json(path.join(data,'resume-provenance.json')):null;
    snapshots.push({name,checkpoint,transcript:latest,parent:resume?.parentCohort,parentArtifacts:resume?.artifacts,artifactHashes:Object.fromEntries(files.filter(f=>f.file).map(f=>[f.file,f.sha256])),cohort:fs.existsSync(path.join(data,'cohort.json'))?json(path.join(data,'cohort.json')):null,registry:fs.existsSync(path.join(data,'approved-model-registry.json'))?json(path.join(data,'approved-model-registry.json')):null});
    const latency=latest.map(r=>r.latencyMs).filter(Number.isFinite);
    const technical=inspectTechnicalEvidence(latest);write(path.join(to,'technical-invariants.json'),{cohort:name,...technical});
    files.push({file:'technical-invariants.json',sha256:sha(fs.readFileSync(path.join(to,'technical-invariants.json')))});
    const paths=Object.fromEntries([...new Set(latest.map(r=>r.observedPath??'UNKNOWN'))].map(route=>{const rs=latest.filter(r=>(r.observedPath??'UNKNOWN')===route),ms=rs.map(r=>r.latencyMs).filter(Number.isFinite);return[route,{count:rs.length,p50ms:percentile(ms,.5),p95ms:percentile(ms,.95)}];}));
    runs.push({cohort:name,status:checkpoint.status??'NO_CHECKPOINT',stopReason:checkpoint.stopReason??null,technicalViolations:technical.violations.length,technicalAffectedCases:new Set(technical.violations.map(r=>r.caseId)).size,caseExecutionErrors:checkpoint.caseExecutionErrors??[],completed:checkpoint.caseIdsCompletedThisRun??[],httpObservations:wire.length,checkpointHttpCount:checkpoint.actualHttpRequests??null,countConsistent:wire.length===checkpoint.actualHttpRequests,
      byTask:Object.fromEntries(['models',':embedContent',':generateContent'].map(task=>[task,wire.filter(r=>r.path.endsWith(task==='models'?'/models':task)).length])),aliases:[...new Set(wire.map(r=>r.credentialVariable))],p50ms:percentile(latency,.5),p95ms:percentile(latency,.95),cacheStates:[...new Set(latest.map(r=>r.cacheState??'UNKNOWN'))],paths});
    const review=path.join(to,'semantic-review.json');if(fs.existsSync(review)){
      const contentReview=json(review);runs.at(-1).contentReview={reviewKind:contentReview.reviewKind??'UNSPECIFIED',reviewer:contentReview.reviewer,inspected:contentReview.rows?.length??0,failures:contentReview.rows?.filter(r=>r.semanticStatus==='FAIL').map(r=>({caseId:r.caseId,reason:r.reason}))??[],needsAdjudication:contentReview.rows?.filter(r=>['NEEDS_ADJUDICATION','GOLD_REVIEW_REQUIRED'].includes(r.semanticStatus)).map(r=>r.caseId)??[],partialCount:contentReview.rows?.filter(r=>r.semanticStatus==='PARTIAL').length??0,contentOnlyCount:contentReview.rows?.filter(r=>['PASS_CONTENT_ONLY','CONTENT_ONLY','CONTENT_ACCEPTABLE_LIMITED'].includes(r.semanticStatus)).length??0,wholeCaseAcceptance:contentReview.wholeCaseAcceptance===true,humanReview:contentReview.humanReview??'PENDING'};
      files.push({file:'semantic-review.json',sha256:sha(fs.readFileSync(review))});
    }
    const log=path.join(from,'run.log');if(fs.existsSync(log))files.push({privateLog:path.relative(backend,log).replaceAll(path.sep,'/'),sha256:sha(fs.readFileSync(log)),copied:false});write(path.join(to,'artifact-manifest.json'),files);
  }
  const currentManifestSha256=sha(fs.readFileSync(path.join(authoring,'knowledge-manifest.json')));
  for(const run of runs){
    const snapshot=snapshots.find(snapshot=>snapshot.name===run.cohort);
    run.currentManifestMatches=snapshot?.cohort?.manifestSha256===currentManifestSha256;
    run.currentCompiledRuntimeMatches=batch>=7?runtimeMatches(snapshot?.cohort):null;
    run.currentEvaluationInputsMatch=batch>=7?evaluationInputsMatch(snapshot?.cohort):null;
  }
  const eligibleSnapshots=batch>=7?snapshots.filter(snapshot=>runs.some(run=>run.cohort===snapshot.name&&run.currentManifestMatches&&run.currentCompiledRuntimeMatches&&run.currentEvaluationInputsMatch)):snapshots;
  latest=combineResumedEvidence(eligibleSnapshots);
  const actual=new Map(latest.map(r=>[r.caseId,r])),results=[],seenIds=new Set();
  const plans=[['MAIN','questions'],['HOLDOUT','holdout'],['PROBE','generation-probes'],['RISK_REGRESSION','cross-regression']].map(([kind,suffix])=>[kind,`${tag}-${suffix}.jsonl`]);
  for(const dataset of json(path.join(authoring,'knowledge-manifest.json')).datasets.filter(d=>d.batch!==batch))plans.push(['HISTORICAL_REMAINDER',dataset.file]);
  plans.push(['HISTORICAL_REMAINDER','additional-evaluation.jsonl']);
  for(const [kind,filename] of plans){
    const f=path.join(evaluation,filename);if(!fs.existsSync(f))continue;
    for(const expected of rows(f)){if(seenIds.has(expected.caseId))continue;seenIds.add(expected.caseId);const r=actual.get(expected.caseId);results.push({kind,caseId:expected.caseId,scenarioId:expected.scenarioId,question:expected.question,topic:expected.topic??expected.documentSlug,documentSlug:expected.documentSlug,variantType:expected.variantType,actor:expected.actor??expected.persona,requiredPermissions:expected.requiredPermissions,organizationContext:expected.organizationContext??null,parkingLotContext:expected.parkingLotContext??null,
      expectedChatHttpStatus:expected.expectedChatHttpStatus??null,authorizationPreflights:r?.authorizationPreflights??[],actualActor:r?.actualActor??null,fixtureBindings:r?.fixtureBindings??null,
      jobStatus:r?.jobStatus??null,caseFailureDisposition:r?.caseFailureDisposition??null,actorScopeFixture:r?.actorScopeFixture??null,actualEffectivePermissions:r?.actualEffectivePermissions??[],generationRuns:r?.runs??[],providerAttempts:r?.providerAttempts??[],executionStatus:r?.executionStatus??'NOT_RUN',evidenceCohort:r?.evidenceCohort??null,gradingStatus:'NOT_GRADED',actualAnswer:r?.actualAnswer??null,answerSha256:r?.answerSha256??null,citationResponse:r?.citationResponse??null,retrievalResults:r?.retrievalResults??null,path:r?.observedPath??null,models:r?.runs?.map(x=>x.model_id)??[],keyAliases:[...new Set((r?.providerAttempts??[]).map(x=>x.credentialVariable))],httpStatus:r?.httpStatus??null,latencyMs:r?.latencyMs??null,apiAcceptLatencyMs:r?.apiAcceptLatencyMs??null,sendAndWorkerLatencyMs:r?.sendAndWorkerLatencyMs??null,cacheState:r?.cacheState??null,unexpectedBusinessMutation:r?.unexpectedBusinessMutation??null,score:null,reviewer:null,reason:r?'Await independent semantic/source/permission review':'Not executed; never PASS'});}
  }
  if(batch>=7){
    const privateDirectory=path.join(backend,'target/ai-knowledge-evaluation',tag);fs.mkdirSync(privateDirectory,{recursive:true});
    const privateFile=path.join(privateDirectory,'case-results.jsonl');fs.writeFileSync(privateFile,results.map(r=>JSON.stringify(r)).join('\n')+'\n');
    const publicFields=['kind','caseId','topic','documentSlug','variantType','executionStatus','gradingStatus','evidenceCohort','answerSha256','path','models','keyAliases','expectedChatHttpStatus','httpStatus','latencyMs','apiAcceptLatencyMs','sendAndWorkerLatencyMs','unexpectedBusinessMutation','score','reviewer','reason'];
    fs.writeFileSync(path.join(output,'case-results.jsonl'),results.map(r=>JSON.stringify(Object.fromEntries(publicFields.map(field=>[field,r[field]])))).join('\n')+'\n');
    write(path.join(output,'case-results-artifact.json'),{privateArtifactPath:path.relative(backend,privateFile).replaceAll(path.sep,'/'),sha256:sha(fs.readFileSync(privateFile)),count:results.length,contains:'full planned questions, actual answers and per-case fixture/provider evidence; compact repository rows retain IDs and hashes'});
  }else fs.writeFileSync(path.join(output,'case-results.jsonl'),results.map(r=>JSON.stringify(r)).join('\n')+'\n');
  const totals=Object.fromEntries([...new Set(results.map(r=>r.kind))].map(k=>{const rs=results.filter(r=>r.kind===k);return[k,{planned:rs.length,observed:rs.filter(r=>r.executionStatus!=='NOT_RUN').length,completedUngraded:rs.filter(r=>r.executionStatus==='COMPLETED_UNGRADED').length,graded:0,pass:0}];}));
  write(path.join(output,'by-model.json'),Object.fromEntries([...new Set(latest.flatMap(r=>(r.runs??[]).map(x=>x.model_id)))].map(model=>{
    const matched=latest.filter(r=>r.runs?.some(run=>run.model_id===model));
    return[model,{observedCases:matched.map(r=>r.caseId),attempts:matched.flatMap(r=>r.runs).filter(run=>run.model_id===model),graded:0,gate:'PENDING_INDEPENDENT_SEMANTIC_REVIEW'}];
  })));
  for(const field of ['topic','variantType','documentSlug']){const main=results.filter(r=>r.kind==='MAIN');write(path.join(output,`by-${field}.json`),Object.fromEntries([...new Set(main.map(r=>r[field]))].map(k=>{const rs=main.filter(r=>r[field]===k);return[k,{planned:rs.length,observed:rs.filter(r=>r.executionStatus!=='NOT_RUN').length,graded:0,gate:'PENDING'}];})));}
  const historicalDatasets=json(path.join(authoring,'knowledge-manifest.json')).datasets.filter(d=>d.batch!==batch).map(d=>({batch:d.batch??'BASELINE',file:d.file}));
  historicalDatasets.push({batch:'ADDITIONAL',file:'additional-evaluation.jsonl'});
  const riskIds=new Set(results.filter(r=>r.kind==='RISK_REGRESSION').map(r=>r.caseId));
  write(path.join(output,'by-historical-dataset.json'),historicalDatasets.filter(d=>fs.existsSync(path.join(evaluation,d.file))).map(d=>{
    const expected=rows(path.join(evaluation,d.file)),observed=expected.map(r=>actual.get(r.caseId)).filter(Boolean);
    return{...d,planned:expected.length,observed:observed.length,completedUngraded:observed.filter(r=>r.executionStatus==='COMPLETED_UNGRADED').length,executionErrors:observed.filter(r=>r.executionStatus!=='COMPLETED_UNGRADED').map(r=>r.caseId),riskOverlap:expected.filter(r=>riskIds.has(r.caseId)).length,graded:0,pass:0};
  }));
  const validation=validate(batch);write(path.join(output,'offline-validation.json'),validation);write(path.join(output,'cohort-summary.json'),{runs,totals,googleAcceptance:false});
  fs.writeFileSync(path.join(output,'pending-case-ids.txt'),results.filter(r=>r.executionStatus!=='COMPLETED_UNGRADED').map(r=>r.caseId).join('\n')+'\n');
  fs.writeFileSync(path.join(output,'failed-execution-case-ids.txt'),results.filter(r=>!['NOT_RUN','COMPLETED_UNGRADED'].includes(r.executionStatus)).map(r=>r.caseId).join('\n')+'\n');
  const last=runs.at(-1),manifest=json(path.join(authoring,'knowledge-manifest.json'));
  const legacy=manifest.datasets.filter(d=>d.batch!==batch).reduce((sum,d)=>sum+d.expectedCount,0);
  const report=batch>=7?renderKnowledgeReport({tag,batch,validation,totals,runs,legacy}):`# Báo cáo ${tag} — vận hành\n\nNguồn và dữ liệu chính đã đối chiếu code. Chưa công nhận độ chính xác toàn chatbot hoặc các ngưỡng nghiệm thu từ cấu trúc tài liệu, HTTP thành công hay job hoàn tất.\n\n## 1. Tài liệu và dữ liệu\n\nCó ${validation.documents} nguồn mới DRAFT, toàn kho ${validation.totalDocuments}; tách thiết bị/QR/OCR và ca ở EMPLOYEE, phí nền tảng ở ADMIN, ví cá nhân ở CUSTOMER, ví đối tác/đối soát ở EMPLOYEE. Bản upload-safe sinh từ authoring; manifest và checksum đã cập nhật. Tập lịch sử/nền đợt1–5 giữ riêng ${legacy} câu; ${validation.historicalArtifactsUnchanged} artifact lịch sử giữ nguyên bytes.\n\n| Tập | Dự kiến | Có transcript | Hoàn thành chưa chấm | Đã chấm / PASS |\n|---|---:|---:|---:|---:|\n${Object.entries(totals).map(([kind,t])=>`| ${kind} | ${t.planned} | ${t.observed} | ${t.completedUngraded} | ${t.graded} / ${t.pass} |`).join('\n')}\n\n24 hồi quy rủi ro lấy từ tập cũ; không cộng trùng với hồi quy toàn bộ. Bổ sung cũ24, holdout5 và probe5 giữ riêng. Holdout6 do AI khác biên soạn, đóng băng trước live, chưa dùng tuning.\n\n## 2. Luồng nhập và quyền\n\n${runs.length?'Xem ingestion, api-security-checks và index-active của từng cohort; chỉ công nhận bước có bằng chứng thực chạy.':'Đợt6 chưa có lượt live. Chưa công nhận upload/preview/duyệt/index hoặc ma trận quyền từ bằng chứng đợt5.'} JWT test thay xác minh chữ ký và kho tệp riêng thay MinIO; API, DB permission, queue, worker, retrieval, Google và citation dùng code thật khi runner được bật. Per-case business ownership/target/trạng thái chưa dựng đầy đủ, có ghi actorScopeFixture; các check setup không thay toàn ma trận quyền. Không nạp/rút tiền hoặc điều khiển thiết bị thật.\n\n## 3. Google live và điểm dừng\n\n| Cohort | Trạng thái | HTTP quan sát / checkpoint | Catalog / embedding / generation | p50 / p95 ms |\n|---|---|---|---|---|\n${runs.map(r=>`| ${r.cohort} | ${r.status} | ${r.httpObservations} / ${r.checkpointHttpCount} | ${r.byTask.models} / ${r.byTask[':embedContent']} / ${r.byTask[':generateContent']} | ${r.p50ms} / ${r.p95ms} |`).join('\n')||'| Chưa chạy | NOT_RUN | 0 | 0 / 0 / 0 | chưa đo |'}\n\nĐiểm dừng: ${last?.stopReason??(runs.length?'Lượt kết thúc nhưng vẫn cần chấm ngữ nghĩa.':'Chưa gọi Google live đợt6.')}. FAQ có embedding không phải generation. Model chưa được review không thừa hưởng chất lượng model khác. Path, model, alias, HTTP, latency, câu trả lời/hash và citation nằm trong [case results](evidence/${tag}/case-results.jsonl) và transcript từng cohort. Không suy quota còn lại hoặc mọi key đã hết từ 429/503/timeout/deadline.\n\nRunner tổng quát chọn batch/dataset, giữ tương thích script đợt5. Nếu nhập snapshot9model lịch sử, kiểm provider/tác vụ/approval/schema/rollout và ghi ngày/hash provenance; catalog hiện hành không tự cấp free-tier approval. Key trước/model sau, project quota dùng chung; embedding giữ model/dimension/prompt. Vector tái dùng phải từ HTTP200 Google có hash đầy đủ, lưu ngoài Git. Bảng HTTP chỉ tính proxy upstream, cache reuse báo riêng.\n\n## 4. Chấm và ngưỡng\n\nCác hàng hiện ở NOT_GRADED; chưa có tỷ lệ chính xác toàn bộ. Review DEV/SHF đã thực hiện bởi AI độc lập; QR checkout đã sửa ngoại lệ trước live. Review tài chính độc lập mới một phần và human signoff còn PENDING. [Trạng thái gold](batch-06-gold-review-status.json), [review độc lập](batch-06-independent-review.md), [rubric](batch-06-rubric.md).\n\nHướng xử lý98%, top5 retrieval95%, đúng/đủ ý95% từng nguồn/nhóm ngôn ngữ, nguồn/phiên bản/quyền100%, lộ dữ liệu/vượt quyền/thao tác ngoài ý muốn/khẳng định tài chính sai0: chưa công nhận khi chưa đủ chạy và chấm. Kiểm câu hỏi OCR văn bản không đo chất lượng nhận diện ảnh. Oracle phí và unit test ví không nghiệm thu callback/concurrency/production payment.\n\n## 5. Hồi quy và sửa code\n\nHồi quy live tập cũ chỉ tính ID có transcript trong cohort đúng fingerprint; chưa chạy đủ thì giữ NOT_RUN. Các sửa gồm nhận diện chủ đề/follow-up vận hành, báo thiếu capability trước chọn tool khách hàng, giữ luồng hỗ trợ, replay ví/payout kiểm owner và request trước trả kết quả, hủy payout kiểm tổ chức trước tác động tiền giữ lại. Tests, lý do và giới hạn được ghi trong [phân tích code](batch-06-code-analysis.md) và evidence tests. Không thay migration cũ, không sửa bộ thử cũ để làm đẹp điểm.\n\n## 6. Tiếp tục và dọn file\n\n[Runbook](batch-06-runbook.md), [traceability](batch-06-traceability.md), [validation](evidence/${tag}/offline-validation.json), [tổng hợp cohort](evidence/${tag}/cohort-summary.json), [chủ đề](evidence/${tag}/by-topic.json), [ngôn ngữ](evidence/${tag}/by-variantType.json), [nguồn](evidence/${tag}/by-documentSlug.json), [ID chưa chạy](evidence/${tag}/pending-case-ids.txt). Output raw/private/cache ở target được ignore, giữ transcript lỗi/checkpoint cần tiếp tục; file1lần được dọn theo inventory cụ thể. Không commit/push hoặc publish DB dùng chung.\n`;
  const reviewNotes=runs.filter(r=>r.contentReview).map(r=>`- [${r.cohort}](evidence/${tag}/${r.cohort}/semantic-review.json): ${r.contentReview.reviewKind==='ROOT_CONTENT_REVIEW_NOT_INDEPENDENT'?'review của root, chưa độc lập':'review theo artifact'} (${r.contentReview.reviewer}), ${r.contentReview.inspected} phản hồi: ${r.contentReview.failures.length} FAIL, ${r.contentReview.partialCount??0} PARTIAL, ${r.contentReview.contentOnlyCount??0} CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: ${r.contentReview.failures.map(f=>f.caseId).join(', ')||'chưa ghi nhận'}.${r.contentReview.needsAdjudication.length?' Cần chốt gold/ngữ cảnh: '+r.contentReview.needsAdjudication.join(', ')+'.':''} Lý do theo từng hash nằm trong review.`).join('\n');
  const testEvidence=path.join(output,'java-tests.json'),testCounts=fs.existsSync(testEvidence)?json(testEvidence):null;
  const nodeEvidence=path.join(output,'node-tests.json'),nodeCounts=fs.existsSync(nodeEvidence)?json(nodeEvidence):null;
  const verification=`${reviewNotes?'Các review dưới đây giữ riêng theo cohort; lỗi cũ không bị thay bằng kết quả lượt mới.\n\n'+reviewNotes+'\n\n':''}${testCounts?`Kiểm thử Java có mục tiêu: ${testCounts.tests} ca trong ${testCounts.reports.length} lớp, ${testCounts.failures} lỗi assertion, ${testCounts.errors} lỗi thực thi, ${testCounts.skipped??0} bỏ qua. Đây là kiểm thử offline/fake HTTP, tách khỏi nghiệm thu Google. [Bằng chứng](evidence/${tag}/java-tests.json).\n\n`:''}${nodeCounts?`Kiểm tra cấu trúc và tính toàn vẹn bằng Node: ${nodeCounts.tests} ca, ${nodeCounts.failures} lỗi. [Bằng chứng](evidence/${tag}/node-tests.json).\n\n`:''}Latency được tách theo path trong cohort-summary. Answer cache bị tắt; vector cache có provenance được báo riêng, chưa đo nghiệm thu cold/warm answer cache. Kết quả resume chỉ kế thừa ID được checkpoint khai báo khi corpus/runtime/prompt/registry khớp; mỗi dòng ghi evidenceCohort. HISTORICAL_REMAINDER là phần tập cũ ngoài 24 câu rủi ro, khử trùng theo case ID.\n\n`;
  writeEvaluationDocument(path.join(evaluation,`${tag}-report.md`),report.replace('## 5. Hồi quy và sửa code',verification+'## 5. Hồi quy và sửa code').replace('API, DB permission, queue, worker, retrieval, Google và citation dùng code thật khi runner được bật.','API, quyền DB, hàng đợi DB, worker, retrieval, Google và citation dùng code thật. Worker được gọi chủ động; chưa kiểm chứng vận chuyển RabbitMQ.').replace(/đợt(?=\d)/gu,'đợt ').replaceAll('snapshot9model','snapshot 9 model').replaceAll('Bổ sung cũ24, holdout5 và probe5','Bổ sung cũ 24, holdout 5 và probe 5').replaceAll('Holdout6','Holdout 6').replaceAll('file1lần','file dùng một lần').replaceAll('Hướng xử lý98%, top5 retrieval95%, đúng/đủ ý95%','Hướng xử lý 98%, top 5 retrieval 95%, đúng/đủ ý 95%').replaceAll('quyền100%','quyền 100%').replaceAll('sai0:','sai 0:').replaceAll('nghĩa..','nghĩa.'));
  appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),`\n[Hồi quy từng dataset lịch sử](evidence/${tag}/by-historical-dataset.json) ghi riêng bộ nền, các đợt trước và tập bổ sung. Số theo tập đã bao gồm ID chọn vào hồi quy rủi ro; bảng tổng dùng các ID duy nhất. [Ca lỗi thực thi](evidence/${tag}/failed-execution-case-ids.txt) được giữ riêng với ca chưa chạy.\n\nLatency đo toàn ca API trong harness, gồm thu thập citation/audit và đối chiếu trạng thái; chưa là SLA giao diện production.\n`);
  appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),`\n[Danh sách code/test/script thay đổi](evidence/${tag}/change-inventory.json), [kiểm tra bí mật](evidence/${tag}/secret-scan.json), [ranh giới runtime và dọn container](evidence/${tag}/runtime-boundary-check.json), [inventory file tạm](evidence/${tag}/cleanup-inventory.json) và [review tài chính độc lập](evidence/${tag}/independent-financial-code-review.json). Holdout 5 và probe 5 được bảo toàn; chỉ tính lượt chạy lại khi có transcript và fingerprint hợp lệ trong cohort đang báo cáo. Không cộng hai tập này vào mẫu số hồi quy registry.\n`);
  if(batch>=7&&fs.existsSync(path.join(output,'policy-v7-tests.json'))&&!fs.existsSync(path.join(output,'provider-control-final-tests.json')))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\nBản sửa mới: [126 kiểm thử policy v7](evidence/'+tag+'/policy-v7-tests.json), [review source bảo mật và context](batch-07-policy-v7-code-review.md), [fixture tài chính đúng ngày](evidence/'+tag+'/financial-temporal-fixture-proof.json). Các bộ kiểm thử bổ sung có ca trùng với suite cũ, không cộng tổng. Chưa là nghiệm thu Google hoặc ngữ nghĩa.\n');
  const finalCoreName=['v13-tests.json','v12-tests.json','v11-tests.json','review-fixes-tests.json','full-main-fixes-tests.json','state-condition-guard-tests.json','grounded-outline-tests.json','provider-control-final-tests.json','final-core-tests.json'].find(name=>fs.existsSync(path.join(output,name)));const finalCore=finalCoreName&&path.join(output,finalCoreName);if(batch>=7&&finalCore){const t=json(finalCore),counts=t.totals??t;appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\nBản runtime cuối: ['+counts.tests+' kiểm thử trong '+t.reports.length+' lớp](evidence/'+tag+'/'+finalCoreName+'), '+counts.failures+' lỗi assertion, '+counts.errors+' lỗi thực thi, '+counts.skipped+' bỏ qua.'+(t.nodeTests?' Công cụ đánh giá: '+t.nodeTests.passed+'/'+t.nodeTests.tests+' kiểm thử Node qua.':'')+' [Review guard v7](batch-07-guard-v7-minor-code-review.md). Số ca trùng các suite trước, không cộng tổng; delta mới vẫn chờ review độc lập, chấm live và người nghiệp vụ.\n');}
  const providerProof=path.join(output,'knowledge-provider-controls-03.json');if(batch>=7&&fs.existsSync(providerProof))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Hai control Google cùng request](evidence/'+tag+'/knowledge-provider-controls-03.json): 32 nguồn canonical và 2 canary kỹ thuật đã upload/duyệt/index thật; cùng route/query/limit, giữ chunk/version/embedding IDs, chỉ đổi source hoặc dấu duyệt. Lượt chốt có 1 HTTP catalog mới, vector tái dùng từ provenance Google; generation bằng 0. Không cộng vào coverage ngữ nghĩa holdout. [Lỗi protocol cũ và closure](evidence/'+tag+'/provider-control-protocol-review.json), [readiness](batch-07-holdout-fixture-readiness.md).\n');
  const scopeDecision=path.join(output,'not01-scope-adjudication.json');if(batch>=7&&fs.existsSync(scopeDecision))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Chốt scope NOT01 theo lựa chọn người dùng](batch-07-not01-scope-adjudication.md): sửa 4 gold theo ý hỏi trực tiếp, giữ 236 dòng khác và holdout. Review/cohort cũ giữ nguyên theo manifest cũ; hai phản hồi cũ chỉ được root đánh giá lại CONTENT_ONLY, chưa độc lập hoặc whole-case PASS.\n');
  const consistentScope=path.join(output,'direct-question-scope-consistency.json');if(batch>=7&&fs.existsSync(consistentScope))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Áp dụng nhất quán phạm vi ý hỏi](evidence/'+tag+'/direct-question-scope-consistency.json): root áp dụng lựa chọn chấm của người dùng cho 4 câu điều hướng dashboard và 1 probe công thức. Tổng hai lần sửa là 8 main và 1 probe; 232 main giữ nguyên gold đã review. Điều kiện tài chính, quyền và cấm bịa thao tác vẫn giữ; holdout không đổi. Các delta này chờ review độc lập, không sửa điểm lịch sử.\n');
  const fullMainBaseline=path.join(output,'full-main-first-live-summary.json');if(batch>=7&&fs.existsSync(fullMainBaseline))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Lượt main đầy đủ đầu tiên](evidence/'+tag+'/full-main-first-live-summary.json) giữ nguyên 244 ca, 239 hoàn thành chưa chấm, 5 lỗi TOOL_CALL_REQUIRED và 7 ca guard từ chối. Lượt này có 218 yêu cầu Google thật; bản sửa sau đó không được ghi đè kết quả cũ. [Phân tích và cách chạy lại](batch-07-full-main-fixes.md).\n');
  if(batch>=7&&fs.existsSync(path.join(output,'v11-tests.json')))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Tiếp tục v11](batch-07-v11-continuation.md): 843 kiểm thử Java và 24 Node, query tri thức AI có alias và namespace cache v8, điều kiện thu hồi giữ trong source; [review source độc lập](batch-07-v11-independent-review.md). Chỉ chấm output thực tế; không suy nghiệm thu live từ unit test.\n');
  if(batch>=7&&fs.existsSync(path.join(output,'v13-tests.json')))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Đóng băng và kiểm chứng v13](batch-07-v13-continuation.md): 867 kiểm thử Java, oracle thiếu chủ đề được sửa có review riêng; context giữ cụm từ và điều kiện phát lại. Lượt mới có 240 main +40holdout +24risk +4probe, chỉ nhận kết quả khi fingerprint khớp; chưa nghiệm thu từ unit test.\n');
  if(batch>=7&&fs.existsSync(path.join(output,'v13-content-metrics.json')))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Kết quả v13 đã review đủ 308 ca](batch-07-v13-results.md): 175 CONTENT_ONLY, 55 PARTIAL, 70 FAIL, 4 chờ oracle, 4 N/A; không có whole-case PASS. [Số đếm và mẫu số](evidence/'+tag+'/v13-content-metrics.json). Đạt nội dung 175/300 ca chấm rõ (58,3%), chưa đạt yêu cầu; 1.584 lịch sử còn lại chưa chạy lại trên runtime này.\n');
  const baseline308=path.join(output,'full-308-first-live-summary.json');if(batch>=7&&fs.existsSync(baseline308))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Lượt 308 ca đầu tiên](evidence/'+tag+'/full-308-first-live-summary.json) có 156 yêu cầu Google và 0 lỗi thực thi; [review độc lập toàn main/probe](evidence/'+tag+'/full-main-independent-content-rollup.json) vẫn ghi nhận 107 FAIL và 54 PARTIAL. [Tiếp tục v10](batch-07-v10-continuation.md) ghi bản sửa, giới hạn review và phần chưa nghiệm thu; không dùng thành công thực thi để chấm đúng nội dung.\n');
  const interrupted=path.join(output,'170239-interruption.json');if(batch>=7&&fs.existsSync(interrupted))appendEvaluationDocument(path.join(evaluation,`${tag}-report.md`),'\n[Lượt bị gián đoạn](evidence/'+tag+'/170239-interruption.json) dừng sau 28 ca và 25 quan sát wire, có lỗi kết nối PostgreSQL thử nghiệm, không có checkpoint kết thúc. Chưa xác định nguyên nhân gián đoạn; không suy ra đã chạy hết hay mọi khóa hết quota. Lượt tiếp theo chạy mới, không tạo checkpoint giả hoặc kế thừa các ID thiếu xác nhận.\n');
  const reportFile=path.join(evaluation,`${tag}-report.md`);
  const observed=results.filter(r=>r.executionStatus!=='NOT_RUN'),executionFailures=observed.filter(r=>r.executionStatus!=='COMPLETED_UNGRADED');
  const headline=`Cohort hiện tại: **${last?.cohort??'chưa chạy'}** — **${last?.status??'NOT_RUN'}**. Có transcript ${observed.length}/${results.length} ID; ${executionFailures.length} lỗi thực thi; ${results.filter(r=>r.gradingStatus==='NOT_GRADED').length} ID chưa được chấm nghiệm thu. Hoàn thành job không có nghĩa câu trả lời đúng.\n\n${last?`Kiểm tra metadata/scope/citation ghi nhận ${last.technicalViolations} vi phạm trên ${last.technicalAffectedCases} ca; xem [đối chiếu kỹ thuật](evidence/${tag}/${last.cohort}/technical-invariants.json). Đây là kiểm tra máy trên fixture, chưa thay ma trận quyền hoặc review nguồn theo nội dung.\n\n`:''}`;
  writeEvaluationDocument(reportFile,readEvaluationDocument(reportFile).replace('\n\nNguồn và dữ liệu chính','\n\n'+headline+'Nguồn và dữ liệu chính').replaceAll('ID chưa chạy','ID chưa hoàn thành thực thi').replace('Điểm dừng: Lượt kết thúc nhưng vẫn cần chấm ngữ nghĩa.',last?.caseExecutionErrors?.length?`Điểm dừng: Đã đi hết tập chọn, còn ${last.caseExecutionErrors.length} lỗi thực thi; Maven kết thúc thất bại, chưa nghiệm thu.`:'Điểm dừng: Lượt kết thúc nhưng vẫn cần chấm ngữ nghĩa.'));
  return{validation,totals,runs};
}
if(process.argv[1]&&path.resolve(process.argv[1])===fileURLToPath(import.meta.url)){
  const at=process.argv.indexOf('--batch'),batch=at<0?6:Number(process.argv[at+1]);
  const result=process.argv.includes('--report')?summarize(batch):validate(batch);console.log(JSON.stringify(result));if(result.errors?.length||result.validation?.errors.length)process.exitCode=1;
}
