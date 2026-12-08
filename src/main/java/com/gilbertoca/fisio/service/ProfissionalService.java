package com.gilbertoca.fisio.service;

import com.gilbertoca.fisio.infra.QueryLoader;
import com.gilbertoca.fisio.model.Profissional;
import org.sql2o.Connection;
import java.util.List;
import com.gilbertoca.fisio.infra.DataSourceManager;

public class ProfissionalService {

    public ProfissionalService() { }
    
    public Profissional get(Integer id) {
        if (id == null) return null;
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("profissional.get")).addParameter("id", id).executeAndFetchFirst(Profissional.class);
        }
    }

    public List<Profissional> getAll() {
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("profissional.getAll")).executeAndFetch(Profissional.class);
        }
    }

    public Integer create(Profissional profissional) {
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("profissional.create"), true)
                    .bind(profissional).executeUpdate().getKey(Integer.class);
        }
    }

    public void update(Profissional profissional) {
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            conn.createQuery(QueryLoader.get("profissional.update")).bind(profissional).executeUpdate();
        }
    }

    /**
     * Guard de deleção na MESMA transação do DELETE (mesmo princípio de
     * ProcedimentoService.delete): profissional com sessões na agenda não é
     * apagável.
     */
    public void delete(Integer id) {
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            Long dependentes = conn.createQuery(QueryLoader.get("profissional.countDependentes"))
                    .addParameter("id", id)
                    .executeScalar(Long.class);
            if (dependentes != null && dependentes > 0) {
                throw new IllegalStateException(
                        "Profissional não pode ser excluído: existem sessões ou um usuário vinculado a ele.");
            }
            conn.createQuery(QueryLoader.get("profissional.delete"))
                    .addParameter("id", id)
                    .executeUpdate();
            conn.commit();
        }
    }

    public List<Profissional> getAllLikeNome(String nome) {
        try (Connection conn = DataSourceManager.getSql2o().open()) {
            return conn.createQuery(QueryLoader.get("profissional.getAllLikeNome")).addParameter("nome", nome).executeAndFetch(Profissional.class);
        }
    }
}
