package com.gilbertoca.fisio.model.enums;

/**
 * Situação do plano de tratamento (episódio clínico). Um plano nasce ATIVO,
 * termina em CONCLUIDO (alta) ou INTERROMPIDO (abandono/encerramento
 * antecipado). O ciclo de vida é independente da situação das sessões.
 */
public enum PlanoSituacao {
    ATIVO("Ativo"),
    CONCLUIDO("Concluído"),
    INTERROMPIDO("Interrompido");

    private final String label;

    PlanoSituacao(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
