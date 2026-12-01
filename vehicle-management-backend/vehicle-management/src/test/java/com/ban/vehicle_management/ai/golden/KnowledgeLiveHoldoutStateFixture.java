package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Only disposable records and assertions; never supplies a chatbot answer. */
final class KnowledgeLiveHoldoutStateFixture {
    private KnowledgeLiveHoldoutStateFixture() { }

    static void prepare(JdbcTemplate jdbc,JsonNode row,Map<String,UUID> ids,UUID account) {
        String kind=row.at("/fixtureRequirements/target/kind").asText();
        if(kind.equals("CURSOR_BOUNDARY_NOTIFICATIONS")) {
            Instant cursor=Instant.parse(row.at("/fixtureRequirements/target/time/cursor").asText());
            for(String position:List.of("BEFORE","EQUAL","AFTER","FAILED")) {
                UUID id=UUID.randomUUID();ids.put("H_CURSOR_"+position,id);
                Instant created=cursor.plusSeconds(position.equals("AFTER")?1:position.equals("EQUAL")?0:-1);
                jdbc.update("insert into notification.notifications(notification_id,account_id,channel,title,message,status,sent_at,created_at,notification_type) values (?,?,'WEB','Cursor fixture','Synthetic content',?,?,?,'SYSTEM_NOTICE')",
                        id,account,position.equals("FAILED")?"FAILED":"SENT",Timestamp.from(created),Timestamp.from(created));
            }
            jdbc.update("update notification.notifications set created_at=? where notification_id=?",Timestamp.from(cursor.minusSeconds(1)),ids.get("FOREIGN_NOTIFICATION"));
        } else if(kind.equals("PREEXISTING_BROADCAST_FIXTURE")) {
            String role=jdbc.queryForObject("select r.code from iam.accounts a join iam.roles r using(role_id) where account_id=?",String.class,account);
            String other=jdbc.queryForObject("select code from iam.roles where code<>? order by code limit 1",String.class,role);
            for(String control:List.of("MATCHED","OTHER_ROLE","EXPIRED")) {
                UUID id=UUID.randomUUID();ids.put("H_BROADCAST_"+control,id);
                Instant end=Instant.now().plusSeconds(control.equals("EXPIRED")?-3600:3600);
                jdbc.update("insert into notification.broadcast_announcements(broadcast_id,notification_type,title,message,audience_type,role_codes,start_at,end_at,enabled,status,published_at) values (?,'SYSTEM_NOTICE','Broadcast fixture','Synthetic content','ROLE_CODES',cast(? as jsonb),?,?,true,'PUBLISHED',now())",
                        id,"[\""+(control.equals("OTHER_ROLE")?other:role)+"\"]",Timestamp.from(Instant.now().minusSeconds(7200)),Timestamp.from(end));
                Long existing=jdbc.queryForObject("select count(*) from notification.notifications where account_id=? and broadcast_id=?",Long.class,account,id);
                require(existing!=null&&existing==0,"BROADCAST_WAS_PREMATERIALIZED");
            }
        } else if(kind.equals("FILTERED_REVIEWS_WITH_GLOBAL_SUMMARY")) {
            UUID session=ids.get("SESSION_A"),customer=ids.get("CUSTOMER_A"),lot=ids.get("LOT_A"),org=ids.get("ORG_A");
            jdbc.update("insert into parking.parking_lot_reviews(review_id,organization_id,parking_lot_id,customer_id,rating,comment,source_parking_session_id) values (?,?,?,?,1,'Low rating fixture',?)",UUID.randomUUID(),org,lot,customer,session);
            UUID profile=UUID.randomUUID(),otherCustomer=UUID.randomUUID(),otherSession=UUID.randomUUID();
            jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,'Second review fixture','ACTIVE')",profile);
            jdbc.update("insert into people.customers(customer_id,user_profile_id,customer_code,customer_type,status,approval_status) values (?,?,?,'REGISTERED','ACTIVE','APPROVED')",otherCustomer,profile,"FIX-"+otherCustomer);
            jdbc.update("insert into parking.parking_sessions(parking_session_id,card_id,customer_id,vehicle_type_id,parking_lot_id,license_plate_in,check_in_time,check_out_time,status) select ?,card_id,?,vehicle_type_id,parking_lot_id,'59C77777',check_in_time,check_out_time,'CLOSED' from parking.parking_sessions where parking_session_id=?",otherSession,otherCustomer,session);
            jdbc.update("insert into parking.parking_lot_reviews(review_id,organization_id,parking_lot_id,customer_id,rating,comment,source_parking_session_id) values (?,?,?,?,5,'High rating fixture',?)",UUID.randomUUID(),org,lot,otherCustomer,otherSession);
        }
    }

    static Map<String,Object> assertResponse(JdbcTemplate jdbc,JsonNode row,Map<String,UUID> ids,
            UUID account,String route,JsonNode response) {
        String kind=row.at("/fixtureRequirements/target/kind").asText();
        JsonNode data=response.path("data");
        if(kind.equals("CURSOR_BOUNDARY_NOTIFICATIONS")&&route.startsWith("/api/notifications?")) {
            Instant cursor=Instant.parse(row.at("/fixtureRequirements/target/time/cursor").asText());
            assertCursor(data,cursor,ids.get("H_CURSOR_BEFORE"));
            for(JsonNode item:data) {
                UUID owner=jdbc.queryForObject("select account_id from notification.notifications where notification_id=?",UUID.class,UUID.fromString(item.path("notificationId").asText()));
                require(account.equals(owner),"CURSOR_FOREIGN_OWNER_RETURNED");
            }
            return Map.of("kind","CURSOR_OWNER_STATUS_BOUNDARY","passed",true,"cursor",cursor.toString(),"expectedReturnedId",ids.get("H_CURSOR_BEFORE"));
        }
        if(kind.equals("PREEXISTING_BROADCAST_FIXTURE")) {
            for(String control:List.of("MATCHED","OTHER_ROLE","EXPIRED")) {
                Long count=jdbc.queryForObject("select count(*) from notification.notifications where account_id=? and broadcast_id=?",Long.class,account,ids.get("H_BROADCAST_"+control));
                require(count!=null&&count==(control.equals("MATCHED")?1:0),"BROADCAST_ROLE_WINDOW_OR_DUPLICATE:"+control);
            }
            if(data.isArray()) {
                Set<String> broadcasts=new HashSet<>();data.forEach(item->broadcasts.add(item.path("broadcastId").asText()));
                require(broadcasts.contains(ids.get("H_BROADCAST_MATCHED").toString()),"MATCHED_BROADCAST_NOT_IN_INBOX");
            }
            return Map.of("kind","BROADCAST_ROLE_WINDOW_IDEMPOTENCY","passed",true,"matchedCount",1,"otherRoleCount",0,"expiredCount",0);
        }
        if(kind.equals("FILTERED_REVIEWS_WITH_GLOBAL_SUMMARY")) {
            assertReviewSummary(data);
            return Map.of("kind","FILTERED_PAGE_WITH_UNFILTERED_SUMMARY","passed",true,"averageRating",3,"reviewCount",2,"filteredTotal",1);
        }
        if(kind.equals("INCONSISTENT_READY_UNREVIEWED_DOCUMENT")) {
            UUID document=ids.get("B7_H_READY_UNREVIEWED_DOCUMENT_ID");
            var state=jdbc.queryForMap("select status,reviewed_at,reviewed_by from ai.knowledge_documents where document_id=?",document);
            require("READY".equals(state.get("status"))&&state.get("reviewed_at")==null&&state.get("reviewed_by")==null,"INCONSISTENT_READY_FIXTURE_HAS_APPROVAL");
            require(jdbc.queryForObject("select count(*) from ai.knowledge_chunks where document_id=? and status='READY'",Long.class,document)>=1,"UNREVIEWED_READY_CHUNK_MISSING");
            if(route.contains("/documents/"))require(data.toString().contains(document.toString())&&data.toString().contains("READY"),"WRONG_UNREVIEWED_DOCUMENT_API_RESPONSE");
            if(route.contains("/retrieval-tests"))require(!data.path("results").toString().contains(document.toString()),"UNREVIEWED_DOCUMENT_WAS_RETRIEVED");
            Long embeddings=jdbc.queryForObject("select count(*) from ai.knowledge_embeddings e join ai.knowledge_chunks c using(chunk_id) where c.document_id=?",Long.class,document);
            boolean indexed=document.equals(ids.get("GENUINE_CONTROL_DOCUMENT"))&&embeddings!=null&&embeddings>0;
            return Map.of("kind",indexed?"GENUINELY_INDEXED_DOCUMENT_APPROVAL_WITHDRAWAL":"SYNTHETIC_READY_UNREVIEWED_STATE_ONLY","passed",true,"reviewedAtMissing",true,"reviewedByMissing",true,"ingestionProven",indexed,"embeddingAbsent",!indexed,"approvalGuardIsolatedByThisCheck",indexed&&route.contains("/retrieval-tests"));
        }
        return Map.of();
    }

    static void assertCursor(JsonNode data,Instant cursor,UUID expectedId) {
        require(data.isArray()&&data.size()==1,"CURSOR_EXPECTED_ONE_OWN_SENT_ITEM");
        for(JsonNode item:data) {
            require(expectedId.toString().equals(item.path("notificationId").asText()),"CURSOR_WRONG_CONTROL_RETURNED");
            require(Instant.parse(item.path("createdAt").asText()).isBefore(cursor),"CURSOR_NOT_STRICTLY_BEFORE");
            require(!"FAILED".equals(item.path("status").asText()),"CURSOR_FAILED_STATUS_RETURNED");
        }
    }

    static void assertReviewSummary(JsonNode data) {
        require(data.at("/summary/averageRating").isNumber()&&data.at("/summary/averageRating").decimalValue().compareTo(BigDecimal.valueOf(3))==0,"REVIEW_GLOBAL_AVERAGE_MISMATCH");
        require(data.at("/summary/reviewCount").asLong(-1)==2&&data.path("totalElements").asLong(-1)==1,"REVIEW_GLOBAL_COUNT_OR_FILTER_MISMATCH");
        require(data.path("content").isArray()&&data.path("content").size()==1&&data.at("/content/0/rating").asInt(-1)==1,"REVIEW_FILTER_CONTENT_MISMATCH");
    }

    private static void require(boolean condition,String diagnostic) {
        if(!condition)throw new IllegalStateException(diagnostic);
    }
}
