package com.gilbertoca.fisio.model;

import java.io.Serializable;
import java.time.LocalDateTime; // Alterado para LocalDateTime (Data e Hora)
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import com.gilbertoca.fisio.model.enums.PagamentoOrigem;
import com.gilbertoca.fisio.model.enums.SessaoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoTipo;

public class Sessao implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private LocalDateTime dataHoraInicio;
    private LocalDateTime dataHoraFim;
    private SessaoTipo sessaoTipo;
    private PagamentoOrigem pagamentoOrigem;
    private SessaoSituacao situacao;
    private String observacoesRecepcao;
    /**
     * Registro do atendimento, preenchido na sala (1:1 na própria sessão):
     * textos clínicos + horários reais do atendimento, distintos dos
     * dt_hora_* planejados. A flag abaixo indica registro iniciado.
     */
    private String registroRelato;      // Relato do cliente (escala de dor, sintomas)
    private String registroAvaliacao;   // Testes físicos e palpação
    private String registroConduta;     // O que foi executado (exercícios, manipulações)
    private String registroOrientacoes; // Recomendações para casa ou próximos passos
    private LocalDateTime registroDtInicio; // início real do atendimento
    private LocalDateTime registroDtFim;    // fim real do atendimento
    private Cliente cliente;
    private Profissional profissional;
    private Modalidade modalidade;
    /**
     * Plano de tratamento do ciclo (opcional): sessões avulsas de massoterapia
     * ou drenagem podem ficar sem plano (RN04). O plano agrupa as sessões do
     * pacote/mensalidade e é a origem do contador realizadas/previstas.
     */
    private PlanoTratamento plano;
    private List<SessaoProcedimento> procedimentos = new ArrayList<>();

    public Sessao() {this.situacao = SessaoSituacao.AGENDADA;}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public LocalDateTime getDataHoraInicio() { return dataHoraInicio; }
    public void setDataHoraInicio(LocalDateTime dataHoraInicio) { this.dataHoraInicio = dataHoraInicio; }
    public LocalDateTime getDataHoraFim() { return dataHoraFim; }
    public void setDataHoraFim(LocalDateTime dataHoraFim) { this.dataHoraFim = dataHoraFim; }
    public SessaoTipo getSessaoTipo() { return sessaoTipo; }
    public void setSessaoTipo(SessaoTipo sessaoTipo) { this.sessaoTipo = sessaoTipo; }
    public PagamentoOrigem getPagamentoOrigem() { return pagamentoOrigem; }
    public void setPagamentoOrigem(PagamentoOrigem pagamentoOrigem) { this.pagamentoOrigem = pagamentoOrigem; }
    public SessaoSituacao getSituacao() { return situacao; }
    public void setSituacao(SessaoSituacao situacao) { this.situacao = situacao; }
    public String getObservacoesRecepcao() { return observacoesRecepcao; }
    public void setObservacoesRecepcao(String observacoesRecepcao) { this.observacoesRecepcao = observacoesRecepcao; }
    public String getRegistroRelato() { return registroRelato; }
    public void setRegistroRelato(String registroRelato) { this.registroRelato = registroRelato; }
    public String getRegistroAvaliacao() { return registroAvaliacao; }
    public void setRegistroAvaliacao(String registroAvaliacao) { this.registroAvaliacao = registroAvaliacao; }
    public String getRegistroConduta() { return registroConduta; }
    public void setRegistroConduta(String registroConduta) { this.registroConduta = registroConduta; }
    public String getRegistroOrientacoes() { return registroOrientacoes; }
    public void setRegistroOrientacoes(String registroOrientacoes) { this.registroOrientacoes = registroOrientacoes; }
    public LocalDateTime getRegistroDtInicio() { return registroDtInicio; }
    public void setRegistroDtInicio(LocalDateTime registroDtInicio) { this.registroDtInicio = registroDtInicio; }
    public LocalDateTime getRegistroDtFim() { return registroDtFim; }
    public void setRegistroDtFim(LocalDateTime registroDtFim) { this.registroDtFim = registroDtFim; }
    public Cliente getCliente() { return cliente; }
    public Integer getClienteId() { return this.cliente != null ? this.cliente.getId() : null; }
    public void setCliente(Cliente cliente) { this.cliente = cliente; }
    public Profissional getProfissional() { return profissional; }
    public Integer getProfissionalId() { return this.profissional != null ? this.profissional.getId() : null; }
    public void setProfissional(Profissional profissional) { this.profissional = profissional; }
    public Modalidade getModalidade() { return modalidade; }
    public Integer getModalidadeId() { return this.modalidade != null ? this.modalidade.getId() : null; }
    public void setModalidade(Modalidade modalidade) { this.modalidade = modalidade; }
    public PlanoTratamento getPlano() { return plano; }
    public Integer getPlanoId() { return this.plano != null ? this.plano.getId() : null; }
    public void setPlano(PlanoTratamento plano) { this.plano = plano; }

    /**
     * Roteiro de condutas do atendimento (sessao_procedimento): coleção
     * DEPENDENTE da sessão — carregada junto com o agregado e gravada na
     * mesma transação do registro. Lista vazia = sem conduta marcada.
     */
    public List<SessaoProcedimento> getProcedimentos() { return procedimentos; }
    public void setProcedimentos(List<SessaoProcedimento> procedimentos) { this.procedimentos = procedimentos; }

    /**
     * Marca uma conduta do catálogo no roteiro do atendimento. O vínculo é
     * da própria sessão: o sessao_id do item sai do agregado, não da tela.
     */
    public void incluirProcedimento(Integer procedimentoId) {
        SessaoProcedimento item = new SessaoProcedimento();
        item.setSessaoId(this.id);
        item.setProcedimentoId(procedimentoId);
        procedimentos.add(item);
    }

    /**
     * O registro do atendimento tem conduta registrada? Regra de domínio do
     * agregado (o registro_conduta é coluna desta sessão): sem conduta, a
     * sessão não pode ser finalizada.
     */
    public boolean possuiConduta() {
        return registroConduta != null && !registroConduta.trim().isEmpty();
    }

    /**
     * Esta sessão, tal como carregada, pode ser finalizada? A máquina de
     * estados do enum autoriza a transição para REALIZADA a partir de
     * AGENDADA/CONFIRMADA/EM_ANDAMENTO, e o registro exige conduta.
     * A página usa esta regra para exibir o botão; o service revalida a
     * situação contra o banco dentro da transação.
     */
    public boolean podeFinalizar() {
        return situacao != null && situacao.podeTransicionarPara(SessaoSituacao.REALIZADA)
                && possuiConduta();
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 79 * hash + Objects.hashCode(this.id);
        hash = 79 * hash + Objects.hashCode(this.dataHoraInicio);
        hash = 79 * hash + Objects.hashCode(this.sessaoTipo);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Sessao other = (Sessao) obj;
        if (!Objects.equals(this.sessaoTipo, other.sessaoTipo)) {
            return false;
        }
        if (!Objects.equals(this.id, other.id)) {
            return false;
        }
        return Objects.equals(this.dataHoraInicio, other.dataHoraInicio);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Sessao{");
        sb.append("id=").append(id);
        sb.append(", dataHoraInicio=").append(dataHoraInicio);
        sb.append(", dataHoraFim=").append(dataHoraFim);
        sb.append(", sessaoTipo=").append(sessaoTipo);
        sb.append(", pagamentoTipo=").append(pagamentoOrigem);
        sb.append(", sessaosituacao=").append(situacao);
        sb.append(", observacoesRecepcao=").append(observacoesRecepcao);
        sb.append(", cliente=").append(cliente);
        sb.append(", profissional=").append(profissional);
        sb.append(", modalidade=").append(modalidade);
        sb.append('}');
        return sb.toString();
    }

}
