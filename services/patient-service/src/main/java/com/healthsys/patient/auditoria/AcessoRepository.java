package com.healthsys.patient.auditoria;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AcessoRepository extends JpaRepository<AcessoAoPaciente, Long> {

    /** Do mais recente para o mais antigo (índice idx_acessos_paciente_data da migração V7). */
    List<AcessoAoPaciente> findByPacienteIdOrderByAcessadoEmDescIdDesc(Integer pacienteId, Pageable limite);
}
