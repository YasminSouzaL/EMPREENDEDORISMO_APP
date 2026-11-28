package com.ex.grupoempr.empreendedorismo.controller;

import com.ex.grupoempr.empreendedorismo.model.Questao;
import com.ex.grupoempr.empreendedorismo.repository.QuestaoRepository;
import com.ex.grupoempr.empreendedorismo.repository.TrilhaRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/questoes")
public class QuestaoController {

    public record NovaQuestao(Long trilhaId, String enunciado, String a, String b, String c,
                              String correta, Integer pontos) {}

    private final QuestaoRepository questaoRepository;
    private final TrilhaRepository trilhaRepository;

    public QuestaoController(QuestaoRepository questaoRepository, TrilhaRepository trilhaRepository) {
        this.questaoRepository = questaoRepository;
        this.trilhaRepository = trilhaRepository;
    }

    @PostMapping
    public ResponseEntity<?> criar(@RequestBody NovaQuestao dto) {
        var trilha = trilhaRepository.findById(dto.trilhaId()).orElse(null);
        if (trilha == null) return ResponseEntity.badRequest().body("Trilha não encontrada");
        String correta = dto.correta() == null ? "" : dto.correta().toUpperCase();
        if (!List.of("A", "B", "C").contains(correta))
            return ResponseEntity.badRequest().body("A resposta correta deve ser A, B ou C");

        Questao q = new Questao();
        q.setTrilha(trilha);
        q.setEnunciado(dto.enunciado());
        q.setAlternativaA(dto.a());
        q.setAlternativaB(dto.b());
        q.setAlternativaC(dto.c());
        q.setRespostaCorreta(correta);
        if (dto.pontos() != null) q.setPontos(dto.pontos());
        return ResponseEntity.ok(questaoRepository.save(q));
    }

    @GetMapping
    public List<Questao> listar(@RequestParam Long trilhaId) {
        return questaoRepository.findByTrilhaId(trilhaId);
    }
}