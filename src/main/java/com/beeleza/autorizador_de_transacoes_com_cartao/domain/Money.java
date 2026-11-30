package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

public record Money(long cents) implements Comparable<Money> {

    public static final Money ZERO = new Money(0);

    public Money {
        if (cents < 0) throw new DomainException("valor não pode ser negativo: " + cents);
    }

    public static Money ofCents(long cents) {
        return new Money(cents);
    }

    public Money plus(Money other)  { return new Money(Math.addExact(cents, other.cents)); }
    public Money minus(Money other) { return new Money(Math.subtractExact(cents, other.cents)); }

    public boolean isZero() { return cents == 0; }
    public boolean isGreaterThan(Money other) { return cents > other.cents; }

    @Override
    public int compareTo(Money o) { return Long.compare(cents, o.cents); }

    @Override
    public String toString() {
        return String.format("R$ %d,%02d", cents / 100, cents % 100);
    }
}
