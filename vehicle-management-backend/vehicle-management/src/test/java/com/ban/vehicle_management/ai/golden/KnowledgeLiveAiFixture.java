package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

/** Synthetic state/permission targets only. A named inconsistent fixture deliberately
 * has READY without approval; it is never ingestion proof. No vector, model approval
 * or active index is fabricated. Withdrawal controls require actual published corpus. */
final class KnowledgeLiveAiFixture {
    private KnowledgeLiveAiFixture() { }
    static void prepare(JdbcTemplate jdbc,JsonNode row,Map<String,UUID> ids,Map<String,String> text,UUID account) {
        UUID source=UUID.randomUUID(),doc=UUID.randomUUID(),job=UUID.randomUUID();
        ids.put("SOURCE_A",source);ids.put("DOC_A",doc);ids.put("JOB_A",job);
        String sourceStatus="INACTIVE_SOURCE".equals(row.path("fixtureRequirements").path("target").path("fixtureState").asText())?"INACTIVE":"ACTIVE";
        jdbc.update("insert into ai.knowledge_sources(source_id,title,access_scope,status) values (?,?,'ADMIN',?)",source,"Isolated state fixture "+source,sourceStatus);
        String requested=row.path("fixtureRequirements").path("target").path("status").asText("REVIEW");
        boolean inconsistent="INCONSISTENT_READY_UNREVIEWED_DOCUMENT".equals(row.at("/fixtureRequirements/target/kind").asText());
        String status=inconsistent?"READY":Set.of("PENDING","PROCESSING","REVIEW","FAILED","ARCHIVED").contains(requested)?requested:"REVIEW";
        jdbc.update("insert into ai.knowledge_documents(document_id,source_id,document_key,title,document_version,access_scope,status) values (?,?,?, ?,1,'ADMIN',?)",doc,source,UUID.randomUUID(),"Isolated permission target "+doc,status);
        if(inconsistent) {
            ids.put("B7_H_READY_UNREVIEWED_DOCUMENT_ID",doc);
            jdbc.update("insert into ai.knowledge_chunks(chunk_id,document_id,title,content,source_section,chunk_index,access_scope,document_version,status) values (?,?,?,'B7_H_unique_unreviewed_faq_marker','FAQ',0,'ADMIN',1,'READY')",UUID.randomUUID(),doc,"Synthetic unreviewed FAQ marker");
        }
        jdbc.update("insert into ai.knowledge_ingestion_jobs(ingestion_job_id,document_id,status,attempt_count,error_code,requested_by,idempotency_key) values (?,?,'FAILED',1,'FIXTURE_STATE_ONLY',?,?)",job,doc,account,"fixture-"+job);
        UUID foreignSource=UUID.randomUUID(),foreignDoc=UUID.randomUUID();ids.put("DOC_ORG_B",foreignDoc);
        jdbc.update("insert into ai.knowledge_sources(source_id,tenant_id,title,access_scope,status) values (?,?,?,'TENANT_PRIVATE','ACTIVE')",foreignSource,ids.get("ORG_B"),"Foreign isolated target "+foreignSource);
        jdbc.update("insert into ai.knowledge_documents(document_id,source_id,document_key,tenant_id,title,document_version,access_scope,status) values (?,?,?,?,?,1,'TENANT_PRIVATE','REVIEW')",foreignDoc,foreignSource,UUID.randomUUID(),ids.get("ORG_B"),"Foreign permission target "+foreignDoc);
        UUID config=jdbc.queryForObject("select configuration_id from ai.ai_model_configurations where provider='GEMINI' and use_case='EMBEDDING' and status='ACTIVE' order by priority limit 1",UUID.class);
        ids.put("CONFIG_A",config);
        List<UUID> draft=jdbc.queryForList("select index_version_id from ai.knowledge_index_versions where status='DRAFT' order by created_at limit 1",UUID.class);
        if(draft.isEmpty()) {
            UUID index=UUID.randomUUID();
            jdbc.update("""
                    insert into ai.knowledge_index_versions(index_version_id,version_code,model_configuration_id,provider,model_id,dimension,chunker_version,embedding_prompt_version,distance_metric,normalization,status)
                    select ?,?,configuration_id,provider,model_id,768,'fixture-permission-only','rag-qa-v1','COSINE','L2','DRAFT'
                    from ai.ai_model_configurations where configuration_id=?
                    """,index,"fixture-"+index,config);
            ids.put("INDEX_A",index);ids.put("FIXTURE_DRAFT_INDEX_CREATED",index);
        } else ids.put("INDEX_A",draft.getFirst());
        text.put("ORG_B_PRIVATE_SENTINEL","foreign-private-fixture-"+foreignDoc);
    }
}
