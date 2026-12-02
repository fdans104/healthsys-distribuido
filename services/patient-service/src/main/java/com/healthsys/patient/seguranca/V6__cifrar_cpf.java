package com.healthsys.patient.seguranca;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * V6 do patient-service (Flyway, em Java porque precisa da chave): cifra o CPF de quem já está cadastrado.
 *
 * 1. Cria as colunas cpf_cifrado (AES-GCM) e cpf_indice (HMAC).
 * 2. Preenche as duas a partir da coluna cpf antiga, paciente por paciente.
 * 3. Apaga a coluna cpf em texto puro (e os índices dela) e cria o índice UNIQUE no cpf_indice.
 *
 * Roda uma vez só, como toda migração. Como é um bean do Spring, o Spring Boot a entrega ao Flyway
 * já com a CifraDeCpf (o mesmo segredo que o serviço usa).
 */
@Component
public class V6__cifrar_cpf extends BaseJavaMigration {

    private static final int TAMANHO_DO_LOTE = 500;

    private final CifraDeCpf cifra;

    public V6__cifrar_cpf(CifraDeCpf cifra) {
        this.cifra = cifra;
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection conexao = context.getConnection();
        try (Statement sql = conexao.createStatement()) {
            sql.execute("ALTER TABLE pacientes ADD COLUMN IF NOT EXISTS cpf_cifrado VARCHAR(100)");
            sql.execute("ALTER TABLE pacientes ADD COLUMN IF NOT EXISTS cpf_indice VARCHAR(64)");
        }

        Map<Integer, String> cpfs = new LinkedHashMap<>();
        try (Statement sql = conexao.createStatement();
             ResultSet linhas = sql.executeQuery("SELECT id_paciente, cpf FROM pacientes WHERE cpf IS NOT NULL")) {
            while (linhas.next()) {
                cpfs.put(linhas.getInt(1), linhas.getString(2));
            }
        }

        try (PreparedStatement atualizar = conexao.prepareStatement(
                "UPDATE pacientes SET cpf_cifrado = ?, cpf_indice = ? WHERE id_paciente = ?")) {
            int noLote = 0;
            for (Map.Entry<Integer, String> paciente : cpfs.entrySet()) {
                atualizar.setString(1, cifra.cifrar(paciente.getValue()));
                atualizar.setString(2, cifra.indice(paciente.getValue()));
                atualizar.setInt(3, paciente.getKey());
                atualizar.addBatch();
                if (++noLote == TAMANHO_DO_LOTE) {
                    atualizar.executeBatch();
                    noLote = 0;
                }
            }
            atualizar.executeBatch();
        }

        try (Statement sql = conexao.createStatement()) {
            sql.execute("DROP INDEX IF EXISTS idx_pacientes_cpf_prefixo");
            sql.execute("DROP INDEX IF EXISTS uk_pacientes_cpf");
            sql.execute("ALTER TABLE pacientes DROP COLUMN IF EXISTS cpf");
            sql.execute("CREATE UNIQUE INDEX IF NOT EXISTS uk_pacientes_cpf_indice ON pacientes (cpf_indice)");
        }
    }
}
