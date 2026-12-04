package com.gilbertoca.fisio.service;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.infra.QueryLoader;
import com.gilbertoca.fisio.model.Modalidade;
import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Prontuario;
import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.enums.PlanoSituacao;
import java.time.LocalDate;
import java.util.List;
import org.sql2o.Connection;

/**
 * Dono do plano de tratamento (episódio clínico / ciclo de sessões).
 *
 * O plano agrupa as sessões de um pacote de fisioterapia ou de um ciclo
 * mensal de Pilates sob o mesmo objetivo terapêutico (RN06). Ele exige um
 * prontuário — criado sob demanda na abertura do plano (RN05) — e é
 * independente do agrupamento financeiro.
 *
 * O progresso (realizadas + faltas / previstas) é calculado nas consultas;
 * o plano nasce ATIVO e termina CONCLUIDO (alta) ou INTERROMPIDO.
 */
public class PlanoTratamentoService {

    private final ProntuarioService prontuarioService = new ProntuarioService();

    public PlanoTratamento get(Integer id) {
        if (id == null) {
            return null;
        }
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("plano.get"))
                    .addParameter("id", id)
                    .executeAndFetchFirst(PlanoTratamento.class);
        }
    }

    /** Planos ATIVOS de todos os clientes — opções do agendamento. */
    public List<PlanoTratamento> listarAtivos() {
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("plano.getAllAtivos"))
                    .executeAndFetch(PlanoTratamento.class);
        }
    }

    /** Todos os planos do cliente, ativos primeiro e mais recentes primeiro. */
    public List<PlanoTratamento> listarPorCliente(Integer clienteId) {
        if (clienteId == null) {
            return List.of();
        }
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("plano.getByCliente"))
                    .addParameter("clienteId", clienteId)
                    .executeAndFetch(PlanoTratamento.class);
        }
    }

    /**
     * Abre um plano de tratamento. Exige cliente (direto ou via prontuário),
     * profissional, modalidade e título; cria o prontuário do cliente se ele
     * ainda não existir (RN05). Nasce ATIVO, com dt_inicio hoje quando não
     * informado.
     */
    public PlanoTratamento criar(PlanoTratamento plano) {
        if (plano == null) {
            throw new IllegalArgumentException("Plano de tratamento não informado.");
        }
        validarCampos(plano);
        Integer clienteId = resolverClienteId(plano);
        Prontuario prontuario = prontuarioService.garantir(clienteId);
        plano.setProntuario(prontuario);
        plano.setCliente(prontuario.getCliente());
        if (plano.getSituacao() == null) {
            plano.setSituacao(PlanoSituacao.ATIVO);
        }
        if (plano.getDtInicio() == null) {
            plano.setDtInicio(LocalDate.now());
        }
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            validarAtores(conn, plano);
            Integer id = conn.createQuery(QueryLoader.get("plano.create"))
                    .bind(plano)
                    .executeUpdate()
                    .getKey(Integer.class);
            conn.commit();
            return get(id);
        }
    }

    /**
     * Atualiza os campos clínicos do plano. Só plano ATIVO é editável; ao
     * mudar para CONCLUIDO/INTERROMPIDO sem dt_fim, a data de hoje é gravada.
     */
    public PlanoTratamento atualizar(PlanoTratamento plano) {
        if (plano == null || plano.getId() == null) {
            throw new IllegalArgumentException("Plano de tratamento não informado.");
        }
        validarCampos(plano);
        PlanoTratamento atual = get(plano.getId());
        if (atual == null) {
            throw new IllegalArgumentException("Plano de tratamento não encontrado.");
        }
        if (!atual.isAtivo()) {
            throw new IllegalStateException("Plano " + atual.getTitulo()
                    + " não está ativo e não pode ser alterado.");
        }
        if (plano.getSituacao() == null) {
            plano.setSituacao(PlanoSituacao.ATIVO);
        }
        if (plano.getSituacao() != PlanoSituacao.ATIVO && plano.getDtFim() == null) {
            plano.setDtFim(LocalDate.now());
        }
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            conn.createQuery(QueryLoader.get("plano.update"))
                    .bind(plano)
                    .executeUpdate();
            conn.commit();
        }
        return get(plano.getId());
    }

    /** Encerra o plano como alta (CONCLUIDO) ou interrupção. */
    public PlanoTratamento encerrar(Integer id, PlanoSituacao situacao) {
        if (id == null) {
            throw new IllegalArgumentException("Plano de tratamento não informado.");
        }
        if (situacao == null || situacao == PlanoSituacao.ATIVO) {
            throw new IllegalArgumentException("Situação de encerramento inválida.");
        }
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            int linhas = conn.createQuery(QueryLoader.get("plano.encerrar"))
                    .addParameter("id", id)
                    .addParameter("situacao", situacao)
                    .addParameter("dtFim", LocalDate.now())
                    .executeUpdate()
                    .getResult();
            if (linhas == 0) {
                throw new IllegalArgumentException("Plano de tratamento não encontrado.");
            }
            conn.commit();
        }
        return get(id);
    }

    private void validarCampos(PlanoTratamento plano) {
        if (plano.getTitulo() == null || plano.getTitulo().trim().isEmpty()) {
            throw new IllegalArgumentException("Informe o título/queixa do plano de tratamento.");
        }
        if (plano.getProfissionalId() == null) {
            throw new IllegalArgumentException("Informe o profissional responsável pelo plano.");
        }
        if (plano.getModalidadeId() == null) {
            throw new IllegalArgumentException("Informe a modalidade do plano.");
        }
        if (plano.getSessoesPrevistas() != null && plano.getSessoesPrevistas() < 1) {
            throw new IllegalArgumentException("O número de sessões previstas deve ser maior que zero.");
        }
    }

    private Integer resolverClienteId(PlanoTratamento plano) {
        if (plano.getClienteId() != null) {
            return plano.getClienteId();
        }
        if (plano.getProntuario() != null && plano.getProntuario().getClienteId() != null) {
            return plano.getProntuario().getClienteId();
        }
        throw new IllegalArgumentException("Cliente do plano de tratamento não informado.");
    }

    /** FKs do plano: profissional e modalidade precisam existir. */
    private void validarAtores(Connection conn, PlanoTratamento plano) {
        Profissional profissional = conn.createQuery(QueryLoader.get("profissional.get"))
                .addParameter("id", plano.getProfissionalId())
                .executeAndFetchFirst(Profissional.class);
        if (profissional == null) {
            throw new IllegalArgumentException("Operação cancelada: o profissional informado não existe.");
        }
        Modalidade modalidade = conn.createQuery(QueryLoader.get("modalidade.get"))
                .addParameter("id", plano.getModalidadeId())
                .executeAndFetchFirst(Modalidade.class);
        if (modalidade == null) {
            throw new IllegalArgumentException("Operação cancelada: a modalidade informada não existe.");
        }
    }
}
