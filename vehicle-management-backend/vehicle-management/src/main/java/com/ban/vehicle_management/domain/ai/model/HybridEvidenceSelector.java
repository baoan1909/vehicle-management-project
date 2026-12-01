package com.ban.vehicle_management.domain.ai.model;

import java.util.*;

/** Selects only already eligible search rows, retaining branch scores and bounded document diversity. */
public final class HybridEvidenceSelector {
    public static final String VERSION="facet-evidence-v2";
    private HybridEvidenceSelector() { }
    public static List<HybridSearchRow> auditRows(List<HybridSearchRow> selected,List<HybridSearchRow> candidates) {
        LinkedHashMap<UUID,HybridSearchRow> ordered=new LinkedHashMap<>();
        for(var row:selected)ordered.put(row.chunkId(),row);
        for(var row:candidates)ordered.putIfAbsent(row.chunkId(),row);
        List<HybridSearchRow> result=new ArrayList<>();int rank=1;
        for(var row:ordered.values())result.add(new HybridSearchRow(row.documentId(),row.chunkId(),row.title(),row.content(),row.summary(),row.sourcePage(),row.sourceSection(),row.vectorRank(),row.lexicalRank(),row.vectorScore(),row.lexicalScore(),row.fusedScore(),rank++));
        return List.copyOf(result);
    }
    public static List<HybridSearchRow> select(String query,List<String> facets,List<HybridSearchRow> candidates,int limit,int perDocument) {
        LinkedHashMap<UUID,HybridSearchRow> unique=new LinkedHashMap<>();
        for(var row:candidates)unique.merge(row.chunkId(),row,(existing,incoming)->
                incoming.fusedScore()!=null&&(existing.fusedScore()==null||incoming.fusedScore().compareTo(existing.fusedScore())>0)?incoming:existing);
        List<HybridSearchRow> rows=new ArrayList<>(unique.values()),selected=new ArrayList<>();
        if(limit<1||perDocument<1)return List.of();
        Map<UUID,Set<String>> bodyTerms=new HashMap<>(),titleTerms=new HashMap<>();
        Map<String,Integer> documentFrequency=new HashMap<>();
        // Normalize each body/title once, before scoring any facet. No source text is changed.
        for(var row:rows) {
            Set<String> body=KnowledgeQueryFacets.terms(row.content()==null?"":row.content());
            bodyTerms.put(row.chunkId(),body);
            titleTerms.put(row.chunkId(),KnowledgeQueryFacets.terms(row.title()==null?"":row.title()));
            for(String term:body)documentFrequency.merge(term,1,Integer::sum);
        }
        Map<String,Double> inverseFrequency=new HashMap<>();
        documentFrequency.forEach((term,frequency)->inverseFrequency.put(term,Math.log(1.0+rows.size()/(1.0+frequency))));
        Set<String> queryTerms=KnowledgeQueryFacets.terms(query==null?"":query);
        Map<UUID,Integer> counts=new HashMap<>();
        Set<UUID> selectedIds=new HashSet<>();
        for(String facet:facets) {
            Set<String> terms=KnowledgeQueryFacets.terms(facet);
            HybridSearchRow best=null;double score=0;
            for(var row:rows) {
                if(selectedIds.contains(row.chunkId())||counts.getOrDefault(row.documentId(),0)>=perDocument)continue;
                Set<String> body=bodyTerms.get(row.chunkId());
                Set<String> title=titleTerms.get(row.chunkId());
                long matching=terms.stream().filter(body::contains).count();
                if(matching<Math.max(2,Math.ceil(terms.size()*.6)))continue;
                double overlap=terms.stream().filter(body::contains).mapToDouble(inverseFrequency::get).sum();
                double value=overlap+terms.stream().filter(title::contains).count()*1.5;
                // Facets increase recall; the original question still disambiguates
                // policy guidance from administration actions sharing the same words.
                value+=queryTerms.stream().filter(body::contains).mapToDouble(inverseFrequency::get).sum();
                if(row.lexicalRank()!=null)value+=.5;
                if(value>score){score=value;best=row;}
            }
            if(best!=null){selected.add(best);selectedIds.add(best.chunkId());counts.merge(best.documentId(),1,Integer::sum);}
            if(selected.size()>=limit)break;
        }
        for(var row:rows) {
            if(selected.size()>=limit)break;
            if(!selectedIds.contains(row.chunkId())&&counts.getOrDefault(row.documentId(),0)<perDocument){selected.add(row);selectedIds.add(row.chunkId());counts.merge(row.documentId(),1,Integer::sum);}
        }
        List<HybridSearchRow> ranked=new ArrayList<>();
        for(int index=0;index<selected.size();index++){var r=selected.get(index);ranked.add(new HybridSearchRow(r.documentId(),r.chunkId(),r.title(),r.content(),r.summary(),r.sourcePage(),r.sourceSection(),r.vectorRank(),r.lexicalRank(),r.vectorScore(),r.lexicalScore(),r.fusedScore(),index+1));}
        return List.copyOf(ranked);
    }
}
