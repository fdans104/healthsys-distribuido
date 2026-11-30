package com.healthsys.auth.grpc;

import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.profissional.ProfissionalResponse;
import com.healthsys.auth.profissional.ProfissionalService;
import com.healthsys.auth.usuario.Perfil;
import com.healthsys.grpc.profissionais.BuscarProfissionalRequest;
import com.healthsys.grpc.profissionais.ProfissionalReply;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProfissionaisGrpcServiceTest {

    private final ProfissionalService service = mock(ProfissionalService.class);
    private final ProfissionaisGrpcService grpc = new ProfissionaisGrpcService(service);

    @Test
    @SuppressWarnings("unchecked")
    void devolveOProfissionalDaUnidade() {
        when(service.buscar(7, 1)).thenReturn(
                new ProfissionalResponse(7, "Dra. Ana", Perfil.MEDICO, "CRM-CE 12345", "Cardiologia"));
        StreamObserver<ProfissionalReply> resposta = mock(StreamObserver.class);

        grpc.buscar(BuscarProfissionalRequest.newBuilder().setId(7).build(), resposta);

        ArgumentCaptor<ProfissionalReply> captor = ArgumentCaptor.forClass(ProfissionalReply.class);
        verify(resposta).onNext(captor.capture());
        verify(resposta).onCompleted();
        assertThat(captor.getValue().getNome()).isEqualTo("Dra. Ana");
        assertThat(captor.getValue().getPerfil()).isEqualTo("MEDICO");
    }

    @Test
    @SuppressWarnings("unchecked")
    void profissionalInexistenteViraNotFound() {
        when(service.buscar(99, 1)).thenThrow(new RecursoNaoEncontradoException("Profissional 99 não encontrado"));
        StreamObserver<ProfissionalReply> resposta = mock(StreamObserver.class);

        grpc.buscar(BuscarProfissionalRequest.newBuilder().setId(99).build(), resposta);

        ArgumentCaptor<Throwable> erro = ArgumentCaptor.forClass(Throwable.class);
        verify(resposta).onError(erro.capture());
        verify(resposta, never()).onCompleted();
        assertThat(Status.fromThrowable(erro.getValue()).getCode()).isEqualTo(Status.Code.NOT_FOUND);
    }

    @Test
    void camposAusentesViramTextoVazio() {
        ProfissionalReply reply = ProfissionaisGrpcService.paraResposta(
                new ProfissionalResponse(8, "Enf. Bruno", Perfil.ENFERMEIRO, null, null));

        assertThat(reply.getRegistro()).isEmpty();
        assertThat(reply.getEspecialidade()).isEmpty();
    }
}
