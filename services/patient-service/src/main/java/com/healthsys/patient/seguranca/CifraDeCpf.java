package com.healthsys.patient.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * LGPD: o CPF é guardado cifrado no banco. Quem copiar o banco (ou um backup) não lê o CPF de ninguém.
 *
 * - Cifra: AES-256-GCM, com um IV aleatório a cada gravação. O mesmo CPF gera textos diferentes,
 *   então não dá para descobrir quem tem o mesmo CPF olhando a tabela. O GCM também detecta adulteração.
 *   Formato gravado: "v1:" + Base64(IV de 12 bytes + texto cifrado + etiqueta de 16 bytes).
 * - Índice: HMAC-SHA256 do CPF (64 caracteres hexadecimais). É sempre o mesmo para o mesmo CPF,
 *   o que permite buscar por CPF e impedir CPF repetido sem decifrar a tabela inteira. Sem a chave,
 *   não dá para testar os CPFs possíveis contra o índice.
 *
 * As duas chaves saem de um único segredo (CPF_SEGREDO), cada uma com um rótulo próprio.
 * O script de carga (infra/seed/gerar_pacientes.py) usa exatamente o mesmo esquema.
 */
@Component
public class CifraDeCpf {

    private static final String VERSAO = "v1:";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_ETIQUETA_BITS = 128;
    private static final int TAMANHO_MINIMO_SEGREDO = 32;

    private final SecretKeySpec chaveCifra;
    private final SecretKeySpec chaveIndice;
    private final SecureRandom aleatorio = new SecureRandom();

    public CifraDeCpf(@Value("${app.cpf.segredo}") String segredo) {
        if (segredo == null || segredo.length() < TAMANHO_MINIMO_SEGREDO) {
            throw new IllegalStateException("CPF_SEGREDO precisa ter no mínimo " + TAMANHO_MINIMO_SEGREDO + " caracteres");
        }
        byte[] mestre = segredo.getBytes(StandardCharsets.UTF_8);
        this.chaveCifra = new SecretKeySpec(hmac(mestre, "healthsys:cpf:cifra"), "AES");
        this.chaveIndice = new SecretKeySpec(hmac(mestre, "healthsys:cpf:indice"), "HmacSHA256");
    }

    /** CPF (só dígitos) → texto cifrado para gravar. Nulo continua nulo. */
    public String cifrar(String cpf) {
        if (cpf == null) {
            return null;
        }
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.ENCRYPT_MODE, chaveCifra, new GCMParameterSpec(TAMANHO_ETIQUETA_BITS, iv));
            byte[] cifrado = cifra.doFinal(cpf.getBytes(StandardCharsets.UTF_8));
            byte[] tudo = ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
            return VERSAO + Base64.getEncoder().encodeToString(tudo);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar o CPF", e);
        }
    }

    /** Texto gravado → CPF. Falha se o valor foi adulterado ou cifrado com outro segredo. */
    public String decifrar(String valor) {
        if (valor == null) {
            return null;
        }
        if (!valor.startsWith(VERSAO)) {
            throw new IllegalStateException("CPF gravado num formato desconhecido");
        }
        try {
            byte[] tudo = Base64.getDecoder().decode(valor.substring(VERSAO.length()));
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.DECRYPT_MODE, chaveCifra, new GCMParameterSpec(TAMANHO_ETIQUETA_BITS, tudo, 0, TAMANHO_IV));
            byte[] cpf = cifra.doFinal(tudo, TAMANHO_IV, tudo.length - TAMANHO_IV);
            return new String(cpf, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Não foi possível decifrar o CPF (segredo errado ou dado adulterado)", e);
        }
    }

    /** Índice de busca do CPF (só dígitos). Nulo continua nulo. */
    public String indice(String cpf) {
        if (cpf == null) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chaveIndice);
            return HexFormat.of().formatHex(mac.doFinal(cpf.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao calcular o índice do CPF", e);
        }
    }

    private static byte[] hmac(byte[] chave, String rotulo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(chave, "HmacSHA256"));
            return mac.doFinal(rotulo.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao derivar as chaves do CPF", e);
        }
    }
}
