package com.ex.grupoempr.empreendedorismo.controller;

import com.ex.grupoempr.empreendedorismo.model.Aluno;
import com.ex.grupoempr.empreendedorismo.model.Resposta;
import com.ex.grupoempr.empreendedorismo.repository.AlunoRepository;
import com.ex.grupoempr.empreendedorismo.repository.RespostaRepository;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/relatorios")
public class RelatorioController {

    private final RespostaRepository respostaRepository;
    private final AlunoRepository alunoRepository;

    public RelatorioController(RespostaRepository respostaRepository, AlunoRepository alunoRepository) {
        this.respostaRepository = respostaRepository;
        this.alunoRepository = alunoRepository;
    }

    @GetMapping("/trilha/{trilhaId}")
    public List<Map<String, Object>> porTrilha(@PathVariable Long trilhaId) {
        List<Resposta> respostas = respostaRepository.findByQuestaoTrilhaId(trilhaId);
        List<Map<String, Object>> linhas = new ArrayList<>();

        for (Aluno a : alunoRepository.findByTrilhaId(trilhaId)) {
            long respondidas = respostas.stream()
                    .filter(r -> r.getAluno().getId().equals(a.getId())).count();
            long acertos = respostas.stream()
                    .filter(r -> r.getAluno().getId().equals(a.getId()) && r.isAcertou()).count();

            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("aluno", a.getNome());
            linha.put("respondidas", respondidas);
            linha.put("acertos", acertos);
            linha.put("erros", respondidas - acertos);
            linha.put("pontos", a.getPontos());
            linhas.add(linha);
        }
        return linhas;
    }
}