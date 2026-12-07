package com.gilbertoca.fisio.model;

import com.gilbertoca.fisio.model.enums.PlanoSituacao;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Plano de tratamento / episódio clínico: agrupa as sessões de um ciclo
 * (pacote de fisioterapia ou mensalidade de Pilates) sob um mesmo objetivo
 * terapêutico. O vínculo com o cliente é indireto, via
 * {@link #prontuario} — o plano exige prontuário (RN05).
 *
 * O progresso é calculado no banco: sessões REALIZADA + FALTOU descontam do
 * total previsto (RN06). O agrupamento clínico é independente do faturamento.
 */
public class PlanoTratamento implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private Prontuario prontuario;
    private Cliente cliente;
    private Profissional profissional;
    private Modalidade modalidade;
    private String titulo;
    private String diagnosticoFuncional;
    private String objetivosTerapeuticos;
    private Integer sessoesPrevistas;
    private LocalDate dtInicio;
    private LocalDate dtFim;
    private PlanoSituacao situacao;
    private Integer sessoesRealizadas;
    private Integer sessoesFaltas;
    private Integer sessoesAgendadas;

    public PlanoTratamento() {
        this.situacao = PlanoSituacao.ATIVO;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Prontuario getProntuario() { return prontuario; }
    public Integer getProntuarioId() { return prontuario != null ? prontuario.getId() : null; }
    public void setProntuario(Prontuario prontuario) { this.prontuario = prontuario; }
    public Cliente getCliente() { return cliente; }
    public Integer getClienteId() { return cliente != null ? cliente.getId() : null; }
    public void setCliente(Cliente cliente) { this.cliente = cliente; }
    public Profissional getProfissional() { return profissional; }
    public Integer getProfissionalId() { return profissional != null ? profissional.getId() : null; }
    public void setProfissional(Profissional profissional) { this.profissional = profissional; }
    public Modalidade getModalidade() { return modalidade; }
    public Integer getModalidadeId() { return modalidade != null ? modalidade.getId() : null; }
    public void setModalidade(Modalidade modalidade) { this.modalidade = modalidade; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDiagnosticoFuncional() { return diagnosticoFuncional; }
    public void setDiagnosticoFuncional(String diagnosticoFuncional) { this.diagnosticoFuncional = diagnosticoFuncional; }
    public String getObjetivosTerapeuticos() { return objetivosTerapeuticos; }
    public void setObjetivosTerapeuticos(String objetivosTerapeuticos) { this.objetivosTerapeuticos = objetivosTerapeuticos; }
    public Integer getSessoesPrevistas() { return sessoesPrevistas; }
    public void setSessoesPrevistas(Integer sessoesPrevistas) { this.sessoesPrevistas = sessoesPrevistas; }
    public LocalDate getDtInicio() { return dtInicio; }
    public void setDtInicio(LocalDate dtInicio) { this.dtInicio = dtInicio; }
    public LocalDate getDtFim() { return dtFim; }
    public void setDtFim(LocalDate dtFim) { this.dtFim = dtFim; }
    public PlanoSituacao getSituacao() { return situacao; }
    public void setSituacao(PlanoSituacao situacao) { this.situacao = situacao; }
    public Integer getSessoesRealizadas() { return sessoesRealizadas; }
    public void setSessoesRealizadas(Integer sessoesRealizadas) { this.sessoesRealizadas = sessoesRealizadas; }
    public Integer getSessoesFaltas() { return sessoesFaltas; }
    public void setSessoesFaltas(Integer sessoesFaltas) { this.sessoesFaltas = sessoesFaltas; }
    public Integer getSessoesAgendadas() { return sessoesAgendadas; }
    public void setSessoesAgendadas(Integer sessoesAgendadas) { this.sessoesAgendadas = sessoesAgendadas; }

    /** Sessões que consomem o pacote: realizadas + faltas (RN06). */
    public int getSessoesConsumidas() {
        return (sessoesRealizadas != null ? sessoesRealizadas : 0)
                + (sessoesFaltas != null ? sessoesFaltas : 0);
    }

    /**
     * Sessões já ocupando o pacote sem consumi-lo: agendadas, confirmadas ou
     * em andamento. Elas entram no limite do agendamento em lote para não
     * prometer mais horários do que o plano prevê.
     */
    public int getSessoesPendentes() {
        return sessoesAgendadas != null ? sessoesAgendadas : 0;
    }

    /** Saldo restante do pacote; null quando o plano não tem total previsto. */
    public Integer getSaldo() {
        if (sessoesPrevistas == null) {
            return null;
        }
        return Math.max(0, sessoesPrevistas - getSessoesConsumidas());
    }

    /**
     * Quantas sessões ainda podem ser agendadas: saldo menos o que já está
     * pendente na agenda. Null quando o plano não tem total previsto.
     */
    public Integer getSaldoParaAgendar() {
        if (sessoesPrevistas == null) {
            return null;
        }
        return Math.max(0, sessoesPrevistas - getSessoesConsumidas() - getSessoesPendentes());
    }

    public boolean isAtivo() {
        return situacao == PlanoSituacao.ATIVO;
    }

    /** Diagnóstico funcional preenchido? Exigido para concluir AVALIACAO (RN01). */
    public boolean temDiagnostico() {
        return diagnosticoFuncional != null && !diagnosticoFuncional.trim().isEmpty();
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
        if (!(obj instanceof PlanoTratamento other)) {
            return false;
        }
        return Objects.equals(this.id, other.id);
    }

    @Override
    public String toString() {
        return "PlanoTratamento{id=" + id + ", titulo=" + titulo
                + ", situacao=" + situacao + '}';
    }
}
