package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Synthetic negative administration states; never Google catalog/approval evidence. */
final class KnowledgeLiveModelStateFixture implements AutoCloseable {
    private final JdbcTemplate jdbc;
    private final String kind;
    private final List<Map<String,Object>> originalActive=new ArrayList<>();
    private final List<UUID> temporaryConfigurations=new ArrayList<>();
    private UUID catalogConfiguration;
    private String temporaryModel;
    private boolean restored;

    static KnowledgeLiveModelStateFixture prepare(JdbcTemplate jdbc,JsonNode row,Map<String,UUID> ids) {
        String kind=row.at("/fixtureRequirements/target/kind").asText();
        if(!kind.equals("EMBEDDING_CONFIG")&&!kind.equals("ACTIVE_ROLLOUT_GROUP"))return null;
        return new KnowledgeLiveModelStateFixture(jdbc,kind,ids);
    }

    private KnowledgeLiveModelStateFixture(JdbcTemplate jdbc,String kind,Map<String,UUID> ids) {
        this.jdbc=jdbc;this.kind=kind;
        try {
            if(kind.equals("EMBEDDING_CONFIG")) {
                temporaryModel="fixture-capability-"+UUID.randomUUID();catalogConfiguration=UUID.randomUUID();
                jdbc.update("insert into ai.ai_model_catalog(provider,model_id,display_name,supported_actions,status) values ('GEMINI',?,'Synthetic negative capability fixture','[\"generateContent\"]'::jsonb,'CANDIDATE')",temporaryModel);
                temporaryConfigurations.add(catalogConfiguration);
                jdbc.update("insert into ai.ai_model_configurations(configuration_id,provider,use_case,model_id,status,output_dimension,free_tier_approved) values (?,'GEMINI','EMBEDDING',?,'DISABLED',768,false)",catalogConfiguration,temporaryModel);
                ids.put("B7_H_CAPABILITY_MISMATCH_CONFIG_ID",catalogConfiguration);
            } else {
                originalActive.addAll(jdbc.queryForList("select configuration_id,status,rollout_percentage from ai.ai_model_configurations where provider='GEMINI' and use_case='SUPPORT_CHAT' and status='ACTIVE' order by configuration_id"));
                for(var original:originalActive)jdbc.update("update ai.ai_model_configurations set status='DISABLED' where configuration_id=?",original.get("configuration_id"));
                for(int percentage:List.of(70,30)) {
                    UUID id=UUID.randomUUID();temporaryConfigurations.add(id);
                    jdbc.update("insert into ai.ai_model_configurations(configuration_id,provider,use_case,model_id,status,rollout_percentage,free_tier_approved) values (?,'GEMINI','SUPPORT_CHAT',?,'ACTIVE',?,false)",id,"fixture-rollout-"+id,percentage);
                    ids.put("H_ROLLOUT_"+percentage,id);
                }
                ids.put("B7_H_ACTIVE_30_CONFIG_ID",ids.get("H_ROLLOUT_30"));
                require(jdbc.queryForObject("select sum(rollout_percentage) from ai.ai_model_configurations where provider='GEMINI' and use_case='SUPPORT_CHAT' and status='ACTIVE'",Integer.class)==100,"ROLLOUT_FIXTURE_NOT_ISOLATED_100");
            }
        } catch(RuntimeException failure) { close();throw failure; }
    }

    Map<String,Object> assertRejected(int http,JsonNode response) {
        require(http==400,"MODEL_NEGATIVE_FIXTURE_EXPECTED_400");
        if(kind.equals("EMBEDDING_CONFIG")) {
            require(response.toString().contains("embedContent"),"CAPABILITY_BRANCH_NOT_REACHED");
            require("DISABLED".equals(jdbc.queryForObject("select status from ai.ai_model_configurations where configuration_id=?",String.class,catalogConfiguration)),"REJECTED_CONFIG_BECAME_ACTIVE");
            return Map.of("kind","SYNTHETIC_CAPABILITY_REJECTION_NO_PROVIDER_CALL","passed",true,"statusAfter","DISABLED","approvalFabricated",false);
        }
        require(response.toString().contains("Tổng tỷ lệ rollout"),"ROLLOUT_BRANCH_NOT_REACHED");
        List<Integer> percentages=jdbc.queryForList("select rollout_percentage from ai.ai_model_configurations where configuration_id in (?,?) order by rollout_percentage",Integer.class,temporaryConfigurations.get(0),temporaryConfigurations.get(1));
        require(percentages.equals(List.of(30,70)),"REJECTED_ROLLOUT_NOT_ROLLED_BACK");
        return Map.of("kind","SYNTHETIC_ROLLOUT_70_30_REJECT_70_20","passed",true,"afterPercentages",percentages,"approvalFabricated",false);
    }

    @Override public void close() {
        if(restored)return;
        for(UUID id:temporaryConfigurations) {
            jdbc.update("delete from ai.ai_model_warnings where configuration_id=?",id);
            jdbc.update("delete from ai.ai_model_configurations where configuration_id=?",id);
        }
        if(temporaryModel!=null)jdbc.update("delete from ai.ai_model_catalog where provider='GEMINI' and model_id=?",temporaryModel);
        for(var original:originalActive)jdbc.update("update ai.ai_model_configurations set status=?,rollout_percentage=? where configuration_id=?",original.get("status"),original.get("rollout_percentage"),original.get("configuration_id"));
        for(var original:originalActive) {
            var actual=jdbc.queryForMap("select configuration_id,status,rollout_percentage from ai.ai_model_configurations where configuration_id=?",original.get("configuration_id"));
            require(original.equals(actual),"ORIGINAL_MODEL_CONFIGURATION_NOT_RESTORED");
        }
        restored=true;
    }
    private static void require(boolean condition,String diagnostic) { if(!condition)throw new IllegalStateException(diagnostic); }
}
