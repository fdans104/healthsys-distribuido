package com.healthsys.triage.agenda.dto;

import com.healthsys.triage.agenda.Agendamento;
import com.healthsys.triage.agenda.StatusAgendamento;

import java.time.LocalDateTime;

public record AgendamentoResponse(
        Integer id,
        Integer pacienteId,
        String pacienteNome,
        Integer medicoId,
        String medicoNome,
        String especialidade,
        String sala,
        LocalDateTime inicio,
        LocalDateTime fim,
        StatusAgendamento status,
        String codigoCheckin,
        LocalDateTime checkinEm,
        String motivoCancelamento,
        String criadoPorNome,
        Long versao
) {
    public static AgendamentoResponse de(Agendamento a) {
        return new AgendamentoResponse(a.getId(), a.getPacienteId(), a.getPacienteNome(), a.getMedicoId(),
                a.getMedicoNome(), a.getEspecialidade(), a.getSala(), a.getInicio(), a.getFim(), a.getStatus(),
                a.getCodigoCheckin(), a.getCheckinEm(), a.getMotivoCancelamento(), a.getCriadoPorNome(),
                a.getVersao());
    }

    /** O código serve para a recepção dar entrada no paciente; o médico não precisa dele. */
    public AgendamentoResponse semCodigo() {
        return new AgendamentoResponse(id, pacienteId, pacienteNome, medicoId, medicoNome, especialidade, sala,
                inicio, fim, status, null, checkinEm, motivoCancelamento, criadoPorNome, versao);
    }
}
