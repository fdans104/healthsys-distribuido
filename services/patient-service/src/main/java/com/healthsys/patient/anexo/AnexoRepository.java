package com.healthsys.patient.anexo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnexoRepository extends JpaRepository<AnexoPaciente, Long> {

    /** Os mais recentes primeiro. */
    List<AnexoPaciente> findByPacienteIdOrderByIdDesc(Integer pacienteId);

    /** Busca pelo par (anexo, paciente): não dá para abrir o anexo de um paciente pela ficha de outro. */
    Optional<AnexoPaciente> findByIdAndPacienteId(Long id, Integer pacienteId);

    Optional<AnexoPaciente> findFirstByPacienteIdAndCategoriaOrderByIdDesc(Integer pacienteId, CategoriaAnexo categoria);

    boolean existsByPacienteIdAndCategoria(Integer pacienteId, CategoriaAnexo categoria);
}
