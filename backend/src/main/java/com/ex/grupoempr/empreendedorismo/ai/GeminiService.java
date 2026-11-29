package com.ex.grupoempr.empreendedorismo.ai;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;

/** Cliente pequeno: sem chave ou cota, a aplicação continua com orientação local. */
@Service
public class GeminiService {
    public record Reply(String text, String provider, String notice) { }
    private final String key, model;
    private final URI endpoint;
    private final HttpClient client;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final int perMinute, dailyLimit;
    private final Map<String, long[]> usage = new HashMap<>();
    private LocalDate day = LocalDate.now(ZoneOffset.UTC);
    private int dailyCount;
    private long unavailableUntil;

    @Autowired
    public GeminiService(@Value("${GEMINI_API_KEY:}") String key,
            @Value("${enigma.ai.model:${GEMINI_MODEL:gemini-3.1-flash-lite}}") String model,
            @Value("${enigma.ai.requests-per-minute:${GEMINI_REQUESTS_PER_MINUTE:8}}") int perMinute,
            @Value("${enigma.ai.daily-limit:${GEMINI_DAILY_LIMIT:50}}") int dailyLimit) {
        this(key, model, perMinute, dailyLimit, URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"), HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build());
    }
    GeminiService(String key, String model, int perMinute, int dailyLimit, URI endpoint, HttpClient client) {
        this.key=key; this.model=model; this.perMinute=Math.max(1,perMinute); this.dailyLimit=Math.max(1,dailyLimit); this.endpoint=endpoint; this.client=client;
    }
    private synchronized boolean reserve(String actor) {
        long now=System.currentTimeMillis();
        LocalDate current=LocalDate.now(ZoneOffset.UTC);
        if(!current.equals(day)) { day=current; dailyCount=0; usage.clear(); }
        if(now<unavailableUntil || dailyCount>=dailyLimit) return false;
        if(usage.size()>2000) usage.entrySet().removeIf(entry->now-entry.getValue()[0]>=60000);
        long[] counter=usage.computeIfAbsent(actor,ignored->new long[]{now,0});
        if(now-counter[0]>=60000) {counter[0]=now;counter[1]=0;}
        if(counter[1]>=perMinute) return false;
        counter[1]++;dailyCount++;return true;
    }
    @SuppressWarnings("unchecked")
    public Reply generate(String actor, String system, String prompt, String fallback) {
        return generate(actor, system, prompt, fallback, 1000);
    }
    @SuppressWarnings("unchecked")
    public Reply generate(String actor, String system, String prompt, String fallback,int maxTokens) {
        if(key.isBlank()) return new Reply(fallback,"local","Orientação local: Gemini ainda não configurado.");
        if(!reserve(actor)) return new Reply(fallback,"local","Orientação local: limite de uso da IA atingido. Tente mais tarde.");
        try {
            var body=Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text",system))),
                    "contents",List.of(Map.of("role","user","parts",List.of(Map.of("text",prompt)))),
                    "generationConfig",Map.of("temperature",0.2,"maxOutputTokens",maxTokens));
            var request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(20)).header("Content-Type","application/json").header("x-goog-api-key",key).POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200 || response.body().length()>65536) {
                if(response.statusCode()==429) synchronized(this) { unavailableUntil=System.currentTimeMillis()+60000; }
                return new Reply(fallback,"local","Orientação local: Gemini indisponível ou sem cota no momento.");
            }
            Map<String,Object> parsed=mapper.readValue(response.body(),Map.class);
            var candidates=(List<Map<String,Object>>)parsed.getOrDefault("candidates",List.of());
            if(candidates.isEmpty()) return new Reply(fallback,"local","Orientação local: a IA não retornou conteúdo utilizável.");
            var candidate=candidates.get(0);
            if(!"STOP".equals(candidate.getOrDefault("finishReason","STOP"))) return new Reply(fallback,"local","Orientação local: a resposta da IA foi interrompida.");
            var content=(Map<String,Object>)candidate.get("content");
            var parts=(List<Map<String,Object>>)content.getOrDefault("parts",List.of());
            String text=parts.stream().filter(part->!Boolean.TRUE.equals(part.get("thought"))).map(part->String.valueOf(part.getOrDefault("text",""))).reduce("",String::concat).trim();
            if(text.isBlank()) return new Reply(fallback,"local","Orientação local: a IA não retornou texto.");
            return new Reply(text.substring(0,Math.min(text.length(),4000)),"gemini","Comentário gerado por Gemini ("+model+"). Revise antes de tomar decisões pedagógicas.");
        } catch(InterruptedException error) {
            Thread.currentThread().interrupt();
            return new Reply(fallback,"local","Orientação local: solicitação interrompida.");
        } catch(Exception error) {
            // Não registra a chave, o histórico ou dados pedagógicos em logs.
            return new Reply(fallback,"local","Orientação local: não foi possível consultar o Gemini.");
        }
    }
}
