package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.Objects;

public class Merchant {

    private final String id;
    private String name;
    private final Mcc mcc;
    private MerchantStatus status;

    public Merchant(String id, String name, Mcc mcc, MerchantStatus status) {
        this.id = Card.requireLength(id, 32, "id");
        this.name = Card.requireLength(name, 120, "name");
        this.mcc = Objects.requireNonNull(mcc, "mcc");
        this.status = Objects.requireNonNull(status, "status");
    }

    public boolean isActive() {
        return status == MerchantStatus.ACTIVE;
    }

    public void deactivate() { status = MerchantStatus.INACTIVE; }
    public void activate()   { status = MerchantStatus.ACTIVE; }
    public void rename(String newName) { this.name = Card.requireLength(newName, 120, "name"); }

    public String id()             { return id; }
    public String name()           { return name; }
    public Mcc mcc()               { return mcc; }
    public MerchantStatus status() { return status; }
}
