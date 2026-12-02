package com.healthsys.patient.paciente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** A lista sem busca usa findAll(Pageable), herdado do JpaRepository. */
public interface PacienteRepository extends JpaRepository<Paciente, Integer> {

    /** O CPF é cifrado no banco: as buscas usam o índice (HMAC) do CPF, ver CifraDeCpf. */
    boolean existsByCpfIndice(String cpfIndice);

    /** CPF já usado por OUTRO paciente (usado na atualização). */
    boolean existsByCpfIndiceAndIdNot(String cpfIndice, Integer id);

    /** Trecho do nome, sem diferenciar maiúsculas (índice trigram da migração V4). */
    Page<Paciente> findByNomeContainingIgnoreCase(String nome, Pageable pageable);

    /** CPF completo (índice UNIQUE da migração V6). */
    Page<Paciente> findByCpfIndice(String cpfIndice, Pageable pageable);

    long countByCriadoEmGreaterThanEqualAndCriadoEmLessThan(LocalDateTime de, LocalDateTime ate);

    /** Relatório: [mês "AAAA-MM", quantidade]. */
    @Query(value = "SELECT to_char(criado_em, 'YYYY-MM') AS mes, count(*) FROM pacientes "
            + "WHERE criado_em >= :de AND criado_em < :ate GROUP BY mes", nativeQuery = true)
    List<Object[]> contarCadastrosPorMes(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate);

    /** Relatório: [índice da faixa etária (0 a 4), quantidade], com a idade completa em "hoje". */
    @Query(value = "SELECT CASE WHEN idade <= 12 THEN 0 WHEN idade <= 17 THEN 1 WHEN idade <= 39 THEN 2 "
            + "WHEN idade <= 59 THEN 3 ELSE 4 END AS faixa, count(*) "
            + "FROM (SELECT date_part('year', age(CAST(:hoje AS date), data_nascimento)) AS idade FROM pacientes) i "
            + "GROUP BY faixa", nativeQuery = true)
    List<Object[]> contarPorFaixaEtaria(@Param("hoje") LocalDate hoje);
}
