package com.healthsys.patient.seguranca;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

/**
 * Cifra o CPF ao gravar e decifra ao ler, sem o resto do código perceber: Paciente.getCpf() devolve os
 * 11 dígitos, mas a coluna "cpf_cifrado" só tem texto cifrado. O Spring entrega a CifraDeCpf ao Hibernate.
 */
@Component
@Converter
public class CpfCifradoConverter implements AttributeConverter<String, String> {

    private final CifraDeCpf cifra;

    public CpfCifradoConverter(CifraDeCpf cifra) {
        this.cifra = cifra;
    }

    @Override
    public String convertToDatabaseColumn(String cpf) {
        return cifra.cifrar(cpf);
    }

    @Override
    public String convertToEntityAttribute(String valorGravado) {
        return cifra.decifrar(valorGravado);
    }
}
