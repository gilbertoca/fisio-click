package com.gilbertoca.fisio.service;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.infra.QueryLoader;
import com.gilbertoca.fisio.model.Cliente;
import com.gilbertoca.fisio.model.Prontuario;
import org.sql2o.Connection;

/**
 * Dono do prontuário permanente do cliente (anamnese/condições de base).
 *
 * O prontuário é 1:0..1 com o cliente e nasce sob demanda (RN05): o cadastro
 * e a agenda não o exigem; ele é criado quando o profissional registra algum
 * dado clínico ou quando um plano de tratamento é aberto (o plano exige
 * prontuário). A gravação atualiza dt_atualizacao.
 */
public class ProntuarioService {

    /** Prontuário do cliente, ou null se ainda não existe. */
    public Prontuario getByCliente(Integer clienteId) {
        if (clienteId == null) {
            return null;
        }
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("prontuario.getByCliente"))
                    .addParameter("clienteId", clienteId)
                    .executeAndFetchFirst(Prontuario.class);
        }
    }

    public Prontuario get(Integer id) {
        if (id == null) {
            return null;
        }
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("prontuario.get"))
                    .addParameter("id", id)
                    .executeAndFetchFirst(Prontuario.class);
        }
    }

    /**
     * Grava o prontuário da tela: atualiza o existente ou cria um novo.
     * Prontuário totalmente vazio não é persistido (RN05) — devolve null.
     */
    public Prontuario salvar(Prontuario prontuario) {
        if (prontuario == null) {
            throw new IllegalArgumentException("Prontuário não informado.");
        }
        Integer clienteId = prontuario.getClienteId();
        if (clienteId == null) {
            throw new IllegalArgumentException("Cliente do prontuário não informado.");
        }
        if (prontuario.isVazio()) {
            return null;
        }
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            if (clienteExiste(conn, clienteId) == false) {
                throw new IllegalArgumentException("Operação cancelada: o cliente informado não existe.");
            }
            if (prontuario.getId() == null) {
                conn.createQuery(QueryLoader.get("prontuario.create"))
                        .bind(prontuario)
                        .executeUpdate();
            } else {
                conn.createQuery(QueryLoader.get("prontuario.update"))
                        .bind(prontuario)
                        .executeUpdate();
            }
            conn.commit();
        }
        return getByCliente(clienteId);
    }

    /**
     * Prontuário do cliente, criando um vazio quando ainda não existe. É o
     * gatilho de criação ao abrir um plano de tratamento (RN05).
     */
    public Prontuario garantir(Integer clienteId) {
        Prontuario existente = getByCliente(clienteId);
        if (existente != null) {
            return existente;
        }
        Prontuario novo = new Prontuario();
        Cliente cliente = new Cliente();
        cliente.setId(clienteId);
        novo.setCliente(cliente);
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            if (!clienteExiste(conn, clienteId)) {
                throw new IllegalArgumentException("Operação cancelada: o cliente informado não existe.");
            }
            conn.createQuery(QueryLoader.get("prontuario.create"))
                    .bind(novo)
                    .executeUpdate();
            conn.commit();
        }
        return getByCliente(clienteId);
    }

    private boolean clienteExiste(Connection conn, Integer clienteId) {
        Cliente cliente = conn.createQuery(QueryLoader.get("cliente.get"))
                .addParameter("id", clienteId)
                .executeAndFetchFirst(Cliente.class);
        return cliente != null;
    }
}
