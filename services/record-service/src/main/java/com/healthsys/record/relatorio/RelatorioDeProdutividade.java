package com.healthsys.record.relatorio;

import com.healthsys.record.prontuario.Consulta;
import com.healthsys.record.prontuario.Exame;
import com.healthsys.record.prontuario.Medicamento;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Consultas, exames pedidos e prescrições por profissional da unidade (agregação no MongoDB). */
@Service
public class RelatorioDeProdutividade {

    /** Uma linha da agregação: quem e quantos. */
    record Contagem(Integer profissionalId, String nome, String perfil, long quantidade) {
    }

    private final MongoTemplate mongo;

    public RelatorioDeProdutividade(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<ProdutividadeResponse> gerar(LocalDate inicio, LocalDate fim, int unidadeId) {
        Periodo periodo = Periodo.entre(inicio, fim);
        return juntar(
                contar(Consulta.class, "registradoEm", "registradoPor", periodo, unidadeId),
                contar(Exame.class, "solicitadoEm", "solicitadoPor", periodo, unidadeId),
                contar(Medicamento.class, "prescritoEm", "prescritoPor", periodo, unidadeId));
    }

    private List<Contagem> contar(Class<?> colecao, String campoData, String prefixoAutor, Periodo periodo,
                                  int unidadeId) {
        // Registros anteriores à multiunidade não têm unidade: valem a unidade 1.
        Criteria unidade = unidadeId == 1
                ? Criteria.where("unidadeId").in(1, null)
                : Criteria.where("unidadeId").is(unidadeId);
        Aggregation agregacao = Aggregation.newAggregation(
                Aggregation.match(new Criteria().andOperator(
                        Criteria.where(campoData).gte(periodo.de()).lt(periodo.ate()), unidade)),
                Aggregation.group(prefixoAutor + "Id")
                        .first(prefixoAutor + "Nome").as("nome")
                        .first(prefixoAutor + "Perfil").as("perfil")
                        .count().as("quantidade"));
        return mongo.aggregate(agregacao, mongo.getCollectionName(colecao), Document.class)
                .getMappedResults().stream()
                .map(d -> new Contagem(
                        d.get("_id") instanceof Number id ? id.intValue() : null,
                        d.getString("nome"),
                        d.getString("perfil"),
                        ((Number) d.get("quantidade")).longValue()))
                .toList();
    }

    /** Uma linha por profissional, de quem mais registrou para quem menos registrou. */
    static List<ProdutividadeResponse> juntar(List<Contagem> consultas, List<Contagem> exames,
                                              List<Contagem> prescricoes) {
        Map<Object, ProdutividadeResponse> porProfissional = new LinkedHashMap<>();
        somar(porProfissional, consultas, 0);
        somar(porProfissional, exames, 1);
        somar(porProfissional, prescricoes, 2);
        return porProfissional.values().stream()
                .sorted(Comparator
                        .comparingLong((ProdutividadeResponse p) -> p.consultas() + p.exames() + p.prescricoes())
                        .reversed()
                        .thenComparing(ProdutividadeResponse::nome, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private static void somar(Map<Object, ProdutividadeResponse> total, List<Contagem> contagens, int coluna) {
        for (Contagem c : contagens) {
            Object chave = c.profissionalId() != null ? c.profissionalId() : String.valueOf(c.nome());
            total.merge(chave,
                    new ProdutividadeResponse(c.profissionalId(), c.nome(), c.perfil(),
                            coluna == 0 ? c.quantidade() : 0,
                            coluna == 1 ? c.quantidade() : 0,
                            coluna == 2 ? c.quantidade() : 0),
                    (a, b) -> new ProdutividadeResponse(a.profissionalId(), a.nome(), a.perfil(),
                            a.consultas() + b.consultas(), a.exames() + b.exames(), a.prescricoes() + b.prescricoes()));
        }
    }
}
