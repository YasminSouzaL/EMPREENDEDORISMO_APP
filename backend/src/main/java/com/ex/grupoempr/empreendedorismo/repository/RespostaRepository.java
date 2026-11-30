package com.ex.grupoempr.empreendedorismo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ex.grupoempr.empreendedorismo.model.Resposta;

public interface RespostaRepository extends JpaRepository<Resposta, Long> {
    List<Resposta> findByQuestaoTrilhaId(Long trilhaId);

    boolean existsByAlunoIdAndQuestaoId(Long alunoId, Long questaoId);
}
