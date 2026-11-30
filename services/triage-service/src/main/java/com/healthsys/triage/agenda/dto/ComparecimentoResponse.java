package com.healthsys.triage.agenda.dto;

/**
 * Comparecimento de um médico no período. Só números e o nome do profissional: nenhum paciente (LGPD).
 * - agendadas: consultas marcadas que não foram canceladas;
 * - presentes: o paciente fez check-in (inclui as já concluídas);
 * - faltas: passaram 15 minutos sem check-in;
 * - absenteismo: % de faltas entre as consultas que já têm resultado (presentes + faltas).
 */
public record ComparecimentoResponse(
        Integer medicoId,
        String medicoNome,
        String especialidade,
        int agendadas,
        int presentes,
        int faltas,
        int canceladas,
        double absenteismo
) {
}
