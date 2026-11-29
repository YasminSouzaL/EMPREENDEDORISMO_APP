package com.ex.grupoempr.empreendedorismo.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.*;

@RestController
@RequestMapping("/chat")
public class ChatController {

    public record Linha(String aluno, int respondidas, int acertos, int erros, int pontos) {}
    public record ChatRequest(String pergunta, String trilha, List<Linha> dados) {}

    private static final String SISTEMA = "Você é um assistente pedagógico que ajuda professores a entender o desempenho "
            + "dos alunos em uma trilha de aprendizagem. Responda em português, de forma curta e objetiva, usando SOMENTE "
            + "os dados fornecidos. Se a informação não estiver nos dados, diga que não sabe. Não invente números.";

    @PostMapping("/relatorio")
    public ResponseEntity<?> relatorio(@RequestBody ChatRequest req) {
        if (req.pergunta() == null || req.pergunta().isBlank() || req.pergunta().length() > 500
                || req.dados() == null || req.dados().size() > 100) {
            return ResponseEntity.badRequest().body("Informe uma pergunta de até 500 caracteres e os dados do relatório");
        }
        String chave = System.getenv("ANTHROPIC_API_KEY");
        if (chave != null && !chave.isBlank()) {
            try {
                return ResponseEntity.ok(Map.of("resposta", perguntarIa(chave, req), "modo", "ia"));
            } catch (Exception e) {
                // se a IA falhar, o professor ainda recebe o relatório automático
            }
        }
        return ResponseEntity.ok(Map.of("resposta", respostaLocal(req), "modo", "local"));
    }

    private String dadosEmTexto(ChatRequest req) {
        StringBuilder sb = new StringBuilder("Trilha: " + req.trilha() + "\n");
        for (Linha l : req.dados()) {
            sb.append("- ").append(l.aluno()).append(": ").append(l.respondidas()).append(" respondidas, ")
              .append(l.acertos()).append(" acertos, ").append(l.erros()).append(" erros, ")
              .append(l.pontos()).append(" pontos\n");
        }
        return sb.toString();
    }

    private String perguntarIa(String chave, ChatRequest req) {
        String modelo = System.getenv().getOrDefault("ANTHROPIC_MODEL", "claude-sonnet-5-5");
        Map<String, Object> corpo = Map.of(
                "model", modelo,
                "max_tokens", 600,
                "system", SISTEMA,
                "messages", List.of(Map.of("role", "user",
                        "content", dadosEmTexto(req) + "\nPergunta do professor: " + req.pergunta())));
        Map<?, ?> resposta = RestClient.create().post()
                .uri("https://api.anthropic.com/v1/messages")
                .header("x-api-key", chave)
                .header("anthropic-version", "2023-06-01")
                .body(corpo)
                .retrieve()
                .body(Map.class);
        List<?> conteudo = (List<?>) resposta.get("content");
        return (String) ((Map<?, ?>) conteudo.get(0)).get("text");
    }

    private String respostaLocal(ChatRequest req) {
        List<Linha> d = req.dados();
        if (d.isEmpty()) return "Não há alunos nesta trilha.";
        String p = req.pergunta().toLowerCase();
        int respondidas = d.stream().mapToInt(Linha::respondidas).sum();
        int acertos = d.stream().mapToInt(Linha::acertos).sum();
        int taxa = respondidas == 0 ? 0 : Math.round(acertos * 100f / respondidas);
        Linha melhor = d.stream().max(Comparator.comparingInt(Linha::pontos)).get();
        List<String> atencao = d.stream()
                .filter(l -> l.respondidas() == 0 || l.erros() > l.acertos())
                .map(Linha::aluno).toList();
        String textoAtencao = atencao.isEmpty() ? "nenhum aluno" : String.join(", ", atencao);

        if (p.contains("melhor") || p.contains("destaque") || p.contains("mais acert")) {
            return melhor.aluno() + " teve o melhor desempenho, com " + melhor.pontos() + " pontos e "
                    + melhor.acertos() + " acertos.";
        }
        if (p.contains("atenção") || p.contains("atencao") || p.contains("dificuldade") || p.contains("pior")) {
            return "Precisam de atenção: " + textoAtencao + " (sem respostas ou com mais erros do que acertos).";
        }
        StringBuilder sb = new StringBuilder("Relatório da trilha " + req.trilha() + "\n")
                .append(d.size()).append(" alunos, ").append(respondidas).append(" respostas, taxa de acerto de ")
                .append(taxa).append("%.\n")
                .append("Melhor desempenho: ").append(melhor.aluno()).append(" (").append(melhor.pontos()).append(" pontos).\n")
                .append("Precisam de atenção: ").append(textoAtencao).append(".\n");
        for (Linha l : d) {
            sb.append("• ").append(l.aluno()).append(": ").append(l.acertos()).append(" acertos, ")
              .append(l.erros()).append(" erros, ").append(l.pontos()).append(" pontos\n");
        }
        return sb.toString().trim();
    }
}