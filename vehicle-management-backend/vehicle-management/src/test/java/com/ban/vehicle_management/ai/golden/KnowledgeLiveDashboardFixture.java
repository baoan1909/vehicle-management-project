package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

/** Isolated data and an independent SQL oracle. Values never become model answers. */
final class KnowledgeLiveDashboardFixture {
    private KnowledgeLiveDashboardFixture() { }
    static String applyDeclaredDates(JsonNode row,String route) {
        if(!route.startsWith("/api/dashboard/overview")
                ||route.matches(".*[?&](?:fromDate|toDate)=.*"))return route;
        JsonNode time=row.path("fixtureRequirements").path("target").path("time");
        if(!time.hasNonNull("fromDate")||!time.hasNonNull("toDate"))return route;
        String from=LocalDate.parse(time.path("fromDate").asText()).toString();
        String to=LocalDate.parse(time.path("toDate").asText()).toString();
        return route+(route.contains("?")?"&":"?")+"fromDate="+from+"&toDate="+to;
    }
    static void prepareSnapshot(JdbcTemplate jdbc,Map<String,UUID> ids,JsonNode row) {
        prepare(jdbc,ids);
        Instant snapshot=Instant.parse(row.at("/fixtureRequirements/target/time/clock").asText());
        jdbc.update("delete from parking.parking_sessions where parking_lot_id=? and status in ('LOST_CARD','CANCELLED')",ids.get("LOT_A"));
        jdbc.update("update parking.parking_sessions set check_in_time=?,check_out_time=case when status='CLOSED' then cast(? as timestamptz) else null end where parking_lot_id=?",
                Timestamp.from(snapshot.minusSeconds(7200)),Timestamp.from(snapshot.minusSeconds(3600)),ids.get("LOT_A"));
    }
    static void prepareDeclared(JdbcTemplate jdbc,Map<String,UUID> ids,JsonNode row) {
        JsonNode target=row.at("/fixtureRequirements/target");
        Instant start=OffsetDateTime.parse(target.at("/time/from").asText()).toInstant();
        Instant end=OffsetDateTime.parse(target.at("/time/toExclusive").asText()).toInstant();
        Instant inside=start.plusSeconds(Duration.between(start,end).getSeconds()/2);
        Map<String,UUID> paidInvoices=new HashMap<>();
        for(JsonNode item:target.path("invoices")) {
            String lot=item.path("lot").asText(),status=item.path("status").asText();
            UUID invoice=invoice(jdbc,ids.get("LOT_"+lot),status,item.path("finalAmount").asInt(),status.equals("PAID")?inside.toString():null);
            if(status.equals("PAID"))paidInvoices.putIfAbsent(lot,invoice);
        }
        for(JsonNode item:target.path("assessments")) {
            String lot=item.path("lot").asText();UUID invoice=paidInvoices.get(lot),payment=UUID.randomUUID();
            BigDecimal basis=jdbc.queryForObject("select final_amount from billing.invoices where invoice_id=?",BigDecimal.class,invoice);
            jdbc.update("insert into billing.payments(payment_id,invoice_id,payment_method,amount,status,fund_custody) values (?,?,'CASH',?,'SUCCESS','PARTNER')",payment,invoice,basis);
            jdbc.update("insert into billing.platform_fee_assessments(platform_fee_assessment_id,invoice_id,payment_id,organization_id,requested_transaction_type,resolved_scope,basis_amount,total_fee_amount,fund_custody,collector,amount_fingerprint,status,applied_at) values (?,?,?,?,'PARKING_PAYMENT','ORGANIZATION',?,?,'PARTNER','PLATFORM',?,?,?)",
                    UUID.randomUUID(),invoice,payment,ids.get("ORG_"+lot),basis,item.path("totalFeeAmount").decimalValue(),"fixture-"+payment,item.path("status").asText(),Timestamp.from(inside));
        }
    }
    static void prepare(JdbcTemplate jdbc,Map<String,UUID> ids) {
        UUID lot=ids.get("LOT_A"),org=ids.get("ORG_A");
        jdbc.update("update parking.parking_lots set total_capacity=20 where parking_lot_id=?",lot);
        UUID zone=UUID.randomUUID();
        jdbc.update("insert into parking.zones(zone_id,parking_lot_id,code,name,capacity,status) values (?,?,?,'Active oracle zone',10,'ACTIVE')",zone,lot,"FIX-"+zone);
        jdbc.update("insert into parking.zones(zone_id,parking_lot_id,code,name,capacity,status) values (?,?,?,'Maintenance control',20,'MAINTENANCE')",UUID.randomUUID(),lot,"FIX-"+UUID.randomUUID());
        UUID paid=invoice(jdbc,lot,"PAID",100,"2026-11-27T17:00:00Z");
        invoice(jdbc,lot,"PAID",40,"2026-11-28T16:59:59.999999Z");
        invoice(jdbc,lot,"PAID",80,"2026-11-26T20:00:00Z");
        invoice(jdbc,lot,"PAID",0,"2026-11-28T06:00:00Z");
        invoice(jdbc,lot,"PAID",999,"2026-11-28T17:00:00Z");
        for(String state:List.of("UNPAID","REFUNDED","CANCELLED"))invoice(jdbc,lot,state,777,null);
        invoice(jdbc,ids.get("LOT_B"),"PAID",999999,"2026-11-28T05:00:00Z");
        fee(jdbc,paid,org,"APPLIED",14,"2026-11-27T17:00:00Z");
        UUID reversed=invoice(jdbc,lot,"PAID",0,"2026-11-28T06:00:00Z");
        fee(jdbc,reversed,org,"REVERSED",999,"2026-11-28T05:00:00Z");
        for(String state:List.of("OPEN","CLOSED","LOST_CARD","CANCELLED")) {
            UUID vehicle=UUID.randomUUID(),type=UUID.randomUUID(),card=UUID.randomUUID();
            jdbc.update("insert into catalog.vehicle_types(vehicle_type_id,organization_id,code,name,is_active) values (?,?,?,'Oracle vehicle',true)",vehicle,org,"FIX-"+vehicle);
            jdbc.update("insert into catalog.card_types(card_type_id,code,name,is_active) values (?,?,'Oracle card',true)",type,"FIX-"+type);
            jdbc.update("insert into access_control.cards(card_id,card_number,uid,card_type_id,parking_lot_id,status) values (?,?,?,?,?,'AVAILABLE')",card,"FIX-"+card,"FIX-"+card,type,lot);
            jdbc.update("insert into parking.parking_sessions(parking_session_id,card_id,vehicle_type_id,parking_lot_id,zone_id,license_plate_in,check_in_time,check_out_time,status) values (?,?,?,?,?,'59A99999',cast('2026-11-28T00:00:00Z' as timestamptz),?,?)",UUID.randomUUID(),card,vehicle,lot,zone,state.equals("CLOSED")?Timestamp.from(Instant.parse("2026-11-28T01:00:00Z")):null,state);
        }
    }
    private static UUID invoice(JdbcTemplate jdbc,UUID lot,String status,int amount,String paid) {
        UUID id=UUID.randomUUID();
        jdbc.update("insert into billing.invoices(invoice_id,invoice_no,parking_lot_id,amount,final_amount,status,paid_at) values (?,?,?,?,?,?,?)",id,"FIX-"+id,lot,amount,amount,status,paid==null?null:Timestamp.from(Instant.parse(paid)));return id;
    }
    private static void fee(JdbcTemplate jdbc,UUID invoice,UUID org,String status,int amount,String applied) {
        UUID payment=UUID.randomUUID();
        jdbc.update("insert into billing.payments(payment_id,invoice_id,payment_method,amount,status,fund_custody) values (?,?,'CASH',100,'SUCCESS','PARTNER')",payment,invoice);
        jdbc.update("insert into billing.platform_fee_assessments(platform_fee_assessment_id,invoice_id,payment_id,organization_id,requested_transaction_type,resolved_scope,basis_amount,total_fee_amount,fund_custody,collector,amount_fingerprint,status,applied_at) values (?,?,?,?,'PARKING_PAYMENT','ORGANIZATION',100,?,'PARTNER','PLATFORM',?,?,?)",UUID.randomUUID(),invoice,payment,org,amount,"fixture-"+payment,status,Timestamp.from(Instant.parse(applied)));
    }
    static Map<String,Object> captureAndAssert(JdbcTemplate jdbc,JsonNode row,Map<String,UUID> ids,String path,JsonNode envelope) {
        row=KnowledgeLiveFixtureContract.adapt(row);
        JsonNode data=envelope.path("data");
        Map<String,String> parameters=new HashMap<>();String query=URI.create(path).getQuery();
        if(query!=null)for(String part:query.split("&")){String[] item=part.split("=",2);if(item.length==2)parameters.put(item[0],item[1]);}
        Set<UUID> lots=new LinkedHashSet<>();
        Set<String> permissions=KnowledgeLiveActorFixture.permissions(row);
        if(parameters.containsKey("parkingLotId"))lots.add(UUID.fromString(parameters.get("parkingLotId")));
        else if(permissions.contains("PARKING_SCOPE_PLATFORM"))lots.addAll(List.of(ids.get("LOT_A"),ids.get("LOT_B_A"),ids.get("LOT_B"),ids.get("LOT_EMPTY")));
        else if(permissions.contains("PARKING_SCOPE_PARTNER"))lots.addAll(List.of(ids.get("LOT_A"),ids.get("LOT_B_A"),ids.get("LOT_EMPTY")));
        else row.path("fixtureRequirements").path("actor").path("assignedParkingLotIds").forEach(alias->lots.add(ids.get(alias.asText())));
        if(lots.isEmpty()||lots.contains(null))throw new IllegalStateException("DASHBOARD_ORACLE_MISSING_LOT_SCOPE");
        LocalDate to=LocalDate.parse(data.path("toDate").asText());LocalDate from=LocalDate.parse(data.path("fromDate").asText());
        if(parameters.containsKey("fromDate")&&!from.toString().equals(parameters.get("fromDate")))throw new IllegalStateException("DASHBOARD_DATE_MISMATCH");
        if(parameters.containsKey("toDate")&&!to.toString().equals(parameters.get("toDate")))throw new IllegalStateException("DASHBOARD_DATE_MISMATCH");
        ZoneId zone=ZoneId.of("Asia/Ho_Chi_Minh");Instant start=from.atStartOfDay(zone).toInstant(),end=to.plusDays(1).atStartOfDay(zone).toInstant();
        long days=java.time.temporal.ChronoUnit.DAYS.between(from,to)+1;
        String in=String.join(",",Collections.nCopies(lots.size(),"?"));
        List<Object> args=new ArrayList<>(lots);args.add(Timestamp.from(start));args.add(Timestamp.from(end));
        BigDecimal revenue=jdbc.queryForObject("select coalesce(sum(final_amount),0) from billing.invoices where parking_lot_id in ("+in+") and status='PAID' and paid_at>=? and paid_at<?",BigDecimal.class,args.toArray());
        BigDecimal fee=jdbc.queryForObject("select coalesce(sum(f.total_fee_amount),0) from billing.platform_fee_assessments f join billing.invoices i using(invoice_id) where i.parking_lot_id in ("+in+") and f.status='APPLIED' and f.applied_at>=? and f.applied_at<?",BigDecimal.class,args.toArray());
        List<Object> previousArgs=new ArrayList<>(lots);previousArgs.add(Timestamp.from(start.minus(days,java.time.temporal.ChronoUnit.DAYS)));previousArgs.add(Timestamp.from(start));
        BigDecimal previous=jdbc.queryForObject("select coalesce(sum(final_amount),0) from billing.invoices where parking_lot_id in ("+in+") and status='PAID' and paid_at>=? and paid_at<?",BigDecimal.class,previousArgs.toArray());
        BigDecimal capacity=jdbc.queryForObject("select coalesce(sum(capacity),0) from parking.zones where parking_lot_id in ("+in+") and status='ACTIVE'",BigDecimal.class,lots.toArray());
        Instant snapshot=row.at("/fixtureRequirements/target/time/fixedClockRequired").asBoolean(false)
                ?Instant.parse(row.at("/fixtureRequirements/target/time/clock").asText()):Instant.now();
        List<Object> parkingArgs=new ArrayList<>(lots);parkingArgs.add(Timestamp.from(snapshot));parkingArgs.add(Timestamp.from(snapshot));
        BigDecimal parking=jdbc.queryForObject("select count(*) from parking.parking_sessions where parking_lot_id in ("+in+") and status<>'CANCELLED' and check_in_time<? and (check_out_time is null or check_out_time>=?)",BigDecimal.class,parkingArgs.toArray());
        BigDecimal occupancy=capacity.signum()==0?BigDecimal.ZERO:parking.multiply(BigDecimal.valueOf(100)).divide(capacity,2,RoundingMode.HALF_UP);
        check(data.path("totalRevenue").path("value"),revenue,"totalRevenue");check(data.path("totalRevenue").path("previousValue"),previous,"previousRevenue");
        check(data.path("platformFeeRevenue").path("value"),fee,"platformFeeRevenue");check(data.path("currentParkingCount").path("value"),parking,"currentParkingCount");check(data.path("occupancyRate").path("value"),occupancy,"occupancyRate");
        BigDecimal change=previous.signum()==0?(revenue.signum()==0?BigDecimal.ZERO:BigDecimal.valueOf(100)):revenue.subtract(previous).multiply(BigDecimal.valueOf(100)).divide(previous,2,RoundingMode.HALF_UP);
        check(data.path("totalRevenue").path("changePercent"),change,"revenueChangePercent");
        if(start.equals(Instant.parse("2026-11-27T17:00:00Z"))&&lots.equals(Set.of(ids.get("LOT_A")))) {
            if(revenue.compareTo(BigDecimal.valueOf(140))!=0||fee.compareTo(BigDecimal.valueOf(14))!=0||previous.compareTo(BigDecimal.valueOf(80))!=0||occupancy.compareTo(BigDecimal.valueOf(20))!=0)throw new IllegalStateException("CANONICAL_FINANCIAL_ORACLE_FIXTURE_MISMATCH");
        }
        for(JsonNode lot:data.path("parkingLots")) {
            UUID id=UUID.fromString(lot.path("parkingLotId").asText());
            BigDecimal lotCapacity=jdbc.queryForObject("select coalesce(total_capacity,0) from parking.parking_lots where parking_lot_id=?",BigDecimal.class,id);
            BigDecimal lotParking=jdbc.queryForObject("select count(*) from parking.parking_sessions where parking_lot_id=? and status<>'CANCELLED' and check_in_time<? and (check_out_time is null or check_out_time>=?)",BigDecimal.class,id,Timestamp.from(snapshot),Timestamp.from(snapshot));
            BigDecimal lotOccupancy=lotCapacity.signum()==0?BigDecimal.ZERO:lotParking.multiply(BigDecimal.valueOf(100)).divide(lotCapacity,2,RoundingMode.HALF_UP);
            check(lot.path("occupancyRate"),lotOccupancy,"perLotOccupancyRate");
        }
        if(row.path("caseId").asText().equals("B7-H-DAS02")) {
            if(revenue.compareTo(BigDecimal.valueOf(160000))!=0||fee.compareTo(BigDecimal.valueOf(8000))!=0)
                throw new IllegalStateException("HOLDOUT_CANONICAL_FINANCIAL_FIXTURE_MISMATCH");
            Instant declaredStart=OffsetDateTime.parse(row.at("/fixtureRequirements/target/time/from").asText()).toInstant();
            Instant declaredEnd=OffsetDateTime.parse(row.at("/fixtureRequirements/target/time/toExclusive").asText()).toInstant();
            if(!start.equals(declaredStart)||!end.equals(declaredEnd))throw new IllegalStateException("HOLDOUT_FINANCIAL_WINDOW_MISMATCH");
        }
        if("PARKING_SNAPSHOT".equals(row.at("/fixtureRequirements/target/kind").asText())) {
            if(parking.compareTo(BigDecimal.ONE)!=0||occupancy.compareTo(BigDecimal.TEN)!=0)
                throw new IllegalStateException("HOLDOUT_SNAPSHOT_COUNT_OR_CAPACITY_MISMATCH");
        }
        Map<String,Object> proof=new LinkedHashMap<>();
        proof.put("kind","INDEPENDENT_SQL_AND_CANONICAL_VALUE_ASSERTIONS");proof.put("fromInclusive",start.toString());proof.put("toExclusive",end.toString());
        proof.put("totalRevenue",revenue);proof.put("previousRevenue",previous);proof.put("platformFeeRevenue",fee);proof.put("currentParkingCount",parking);proof.put("occupancyRate",occupancy);proof.put("snapshotAt",snapshot.toString());proof.put("passed",true);
        return proof;
    }
    private static void check(JsonNode actual,BigDecimal expected,String field) {
        if(!actual.isNumber()||actual.decimalValue().compareTo(expected)!=0)throw new IllegalStateException("DASHBOARD_DTO_ORACLE_MISMATCH:"+field+":expected="+expected+":actual="+actual);
    }
}
