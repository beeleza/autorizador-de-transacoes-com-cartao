package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.ResponseCode;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
class ResponseCodeConverter implements AttributeConverter<ResponseCode, String> {

    @Override
    public String convertToDatabaseColumn(ResponseCode attribute) {
        return attribute == null ? null : attribute.code();
    }

    @Override
    public ResponseCode convertToEntityAttribute(String dbData) {
        return dbData == null ? null : ResponseCode.fromCode(dbData);
    }
}
