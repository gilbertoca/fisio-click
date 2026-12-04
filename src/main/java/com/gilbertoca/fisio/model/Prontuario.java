package com.gilbertoca.fisio.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Prontuário permanente do cliente (anamnese/condições de base): alergias,
 * medicamentos de uso contínuo, comorbidades, histórico cirúrgico e
 * observações gerais. Relação 1:0..1 com {@link Cliente} — criado sob demanda
 * (RN05), quando o profissional registra algum dado clínico ou abre um plano
 * de tratamento.
 */
public class Prontuario implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private Cliente cliente;
    private String alergias;
    private String medicamentosUso;
    private String comorbidades;
    private String historicoCirurgico;
    private String observacoesGerais;
    private LocalDateTime dtAtualizacao;

    public Prontuario() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Cliente getCliente() { return cliente; }
    public Integer getClienteId() { return cliente != null ? cliente.getId() : null; }
    public void setCliente(Cliente cliente) { this.cliente = cliente; }
    public String getAlergias() { return alergias; }
    public void setAlergias(String alergias) { this.alergias = alergias; }
    public String getMedicamentosUso() { return medicamentosUso; }
    public void setMedicamentosUso(String medicamentosUso) { this.medicamentosUso = medicamentosUso; }
    public String getComorbidades() { return comorbidades; }
    public void setComorbidades(String comorbidades) { this.comorbidades = comorbidades; }
    public String getHistoricoCirurgico() { return historicoCirurgico; }
    public void setHistoricoCirurgico(String historicoCirurgico) { this.historicoCirurgico = historicoCirurgico; }
    public String getObservacoesGerais() { return observacoesGerais; }
    public void setObservacoesGerais(String observacoesGerais) { this.observacoesGerais = observacoesGerais; }
    public LocalDateTime getDtAtualizacao() { return dtAtualizacao; }
    public void setDtAtualizacao(LocalDateTime dtAtualizacao) { this.dtAtualizacao = dtAtualizacao; }

    /** Algum campo clínico preenchido? Define se há banner de alerta na sala. */
    public boolean temAlertas() {
        return temTexto(alergias) || temTexto(medicamentosUso)
                || temTexto(comorbidades) || temTexto(historicoCirurgico);
    }

    /** Todos os campos clínicos vazios? Nesse caso não se cria o registro (RN05). */
    public boolean isVazio() {
        return !temTexto(alergias) && !temTexto(medicamentosUso)
                && !temTexto(comorbidades) && !temTexto(historicoCirurgico)
                && !temTexto(observacoesGerais);
    }

    private static boolean temTexto(String valor) {
        return valor != null && !valor.trim().isEmpty();
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Prontuario other)) {
            return false;
        }
        return Objects.equals(this.id, other.id);
    }

    @Override
    public String toString() {
        return "Prontuario{id=" + id + ", cliente=" + getClienteId()
                + ", comAlertas=" + temAlertas() + '}';
    }
}
