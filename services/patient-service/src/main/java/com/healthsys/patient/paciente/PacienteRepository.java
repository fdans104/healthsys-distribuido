package com.healthsys.patient.paciente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** A lista sem busca usa findAll(Pageable), herdado do JpaRepository. */
public interface PacienteRepository extends JpaRepository<Paciente, Integer> {

    boolean existsByCpf(String cpf);

    /** CPF já usado por OUTRO paciente (usado na atualização). */
    boolean existsByCpfAndIdNot(String cpf, Integer id);

    /** Trecho do nome, sem diferenciar maiúsculas (índice trigram da migração V4). */
    Page<Paciente> findByNomeContainingIgnoreCase(String nome, Pageable pageable);

    /** Início do CPF, só dígitos (índice de prefixo da migração V4). */
    Page<Paciente> findByCpfStartingWith(String prefixoCpf, Pageable pageable);
}
