package com.ban.vehicle_management.domain.ai.model;

import java.util.*;

/** Search-only facets. The original question and all business identifiers remain unchanged.
 * Never use these phrases as tool arguments or authorization context. */
public final class KnowledgeQueryFacets {
    public static final String VERSION="knowledge-facets-v5";
    public static final int MAX_FACETS=3;
    // After accent folding, ban can mean bản and cho can mean chờ. Retain both:
    // dropping ambiguous words would erase business concepts such as xuất bản/chờ duyệt.
    private static final Set<String> FRAMING=Set.of("toi","minh","em","muon","biet","giai","thich","quan","he","giua","cac","buoc","vi","sao","chung","the","nao","nhu","la","gi","duoc","co","mot","cua","thi");
    private KnowledgeQueryFacets() { }
    public static List<String> plan(String question) {
        if(question==null||question.isBlank())return List.of();
        String q=AssistantIntentRouter.matching(question);
        List<String> requestedAspects=aspects(question);
        LinkedHashSet<String> queries=new LinkedHashSet<>();
        boolean mixedWorkflow=!requestedAspects.isEmpty()
                &&q.matches(".*\\b(?:chi muc|index|catalog|danh muc|mo hinh|model|rollout|embedding|duyet|xuat ban)\\b.*");
        if(AssistantGuideFocus.from(q).module()==AssistantGuideFocus.Module.AI_ADMIN&&!mixedWorkflow) {
            if(q.matches(".*\\b(?:upload|tai len|tai lai)\\b.*")) {
                queries.add("tai lieu dinh dang");
                queries.add("tai len tai lieu");
                queries.add("tai trung");
            }
            if(q.matches(".*\\b(?:cong viec|job|xu ly)\\b.*\\b(?:chay lai|retry)\\b.*"))
                queries.add("cong viec chay lai");
        }
        queries.addAll(requestedAspects);
        return queries.stream().limit(MAX_FACETS).toList();
    }
    /** More presentation aspects do not cause additional database or provider calls. */
    public static List<String> aspects(String question) {
        if(question==null||question.isBlank())return List.of();
        String folded=AssistantIntentRouter.matching(question);
        // The UI's document lifecycle is part of knowledge administration. This is a
        // concept alias, not a claim that a named document is accessible or approved.
        if(folded.matches(".*\\btai lieu\\b.*\\bhieu luc\\b.*"))return List.of("tri thuc hieu luc","tai lieu hieu luc");
        if(folded.matches(".*\\btai lieu\\b.*\\bluu tru\\b.*"))return List.of("tri thuc luu tru","tai lieu luu tru");
        boolean compound=folded.matches(".*\\b(?:quan he|cac buoc|so sanh|khac nhau)\\b.*")
                ||folded.chars().filter(c->c==','||c==';').count()>=2;
        if(!compound)return List.of();
        LinkedHashSet<String> facets=new LinkedHashSet<>();
        for(String part:folded.replaceAll("\\bdoc lap tu\\b", " ").split("[,;?]|\\b(?:va|nhung)\\b")) {
            String phrase=String.join(" ",terms(part));
            if(phrase.split(" ").length>=2&&!phrase.isBlank())facets.add(phrase);
            if(facets.size()>=8)break;
        }
        return List.copyOf(facets);
    }
    public static LinkedHashSet<String> terms(String value) {
        String folded=VietnameseQueryNormalizer.fold(value).replaceAll("\\breview\\b","danh gia");
        LinkedHashSet<String> terms=new LinkedHashSet<>();
        for(String word:folded.split("[^\\p{L}\\p{N}_]+"))
            if(!word.isBlank()&&!FRAMING.contains(word)&&!word.contains("_"))terms.add(word);
        return terms;
    }
}
