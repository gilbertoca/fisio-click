package com.gilbertoca.fisio.infra;

import com.gilbertoca.fisio.model.Sessao;
import org.junit.Test;
import org.sql2o.Connection;

import java.time.LocalDateTime; // Alterado para LocalDateTime (Data e Hora)
import java.time.LocalDate;
import java.util.List;
import org.junit.AfterClass;

import static org.junit.Assert.*;
import org.junit.BeforeClass;

public class Sql2oAgendaDeepGraphTest {

    @BeforeClass
    public static void setUp() {
        String jdbcUrl = "jdbc:h2:mem:fisio_deep_db;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE;TRACE_LEVEL_SYSTEM_OUT=2";
        DataSourceManager.initialize(jdbcUrl, "sa", "", "org.h2.Driver");
        DataSourceManager.runMigrations();

        seedCompleteScenario();
    }

    private static void seedCompleteScenario() {
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            // 1. Inserir Convênio
            Integer idConv = conn.createQuery("INSERT INTO fisio.convenio (nome, cnpj) VALUES (:nome, :cnpj)", true)
                    .addParameter("nome", "Amil Saúde")
                    .addParameter("cnpj", "98765432000188")
                    .executeUpdate().getKey(Integer.class);

            // 2. Inserir Cliente vinculado ao Convênio
            Integer idCli = conn.createQuery("INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, convenio_id) VALUES (:nome, :cpf, :dataNasc, :tel, :idConv)", true)
                    .addParameter("nome", "Mariana Costa")
                    .addParameter("cpf", "55566677788")
                    // Ajuste no método seedCompleteScenario() de inserção do cliente:
                    .addParameter("dataNasc", LocalDate.of(1993, 9, 22)) // Passando LocalDate puro no script H2
                    .addParameter("tel", "8699999999")
                    .addParameter("idConv", idConv)
                    .executeUpdate().getKey(Integer.class);

            // 3. Inserir Profissional
            Integer idProf = conn.createQuery("INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) VALUES (:nome, :cpf, :dtNasc, :email, :tel, :regNum, :regOrg)", true)
                    .addParameter("nome", "Dra. Amanda Rodrigues")
                    .addParameter("cpf", "33333333333")
                    .addParameter("dtNasc", LocalDate.of(1985, 2, 10))
                    .addParameter("email", "amanda@fisioclin.com")
                    .addParameter("tel", "8688888888")
                    .addParameter("regNum", "CREFITO-67890-F")
                    .addParameter("regOrg", "CREFITO-3")
                    .executeUpdate().getKey(Integer.class);

            // 4. Inserir Modalidade
            Integer idMod = conn.createQuery("INSERT INTO fisio.modalidade (nome, valor_base) VALUES (:nome, :valor)", true)
                    .addParameter("nome", "Pilates Clínico Individualizado")
                    .addParameter("valor", 80.00)
                    .executeUpdate().getKey(Integer.class);

            // 5. Agendar Sessão para a data de hoje
            conn.createQuery("INSERT INTO fisio.sessao (cliente_id, profissional_id, modalidade_id, dt_hora_inicio, dt_hora_fim, sessao_tipo, pagamento_origem, sessao_situacao) " +
                            "VALUES (:idCli, :idProf, :idMod, :dataHoraInicio, :dataHoraFim, 'TRATAMENTO', 'CONVENIO', 'AGENDADA')")
                    .addParameter("idCli", idCli)
                    .addParameter("idProf", idProf)
                    .addParameter("idMod", idMod)
                    .addParameter("dataHoraInicio", LocalDateTime.of(2016, 5, 5, 13, 30))
                    .addParameter("dataHoraFim", LocalDateTime.of(2016, 5, 5, 14, 30))
                    .executeUpdate();

            conn.commit();
        }
    }

    @Test
    public void deveCarregarGrafoProfundamenteAninhadoUsandoPropertiesExterno() {
        String sql = QueryLoader.get("sessao.getAll");

        try (Connection conn = DataSourceManager.getSql2o().open()) {
        List<Sessao> agenda = conn.createQuery(sql)
                .addParameter("inicio", (Object) null)
                .addParameter("clienteNome", (Object) null)
                .addParameter("profissionalNome", (Object) null) // sem filtro: todos os registros
                .addParameter("modalidadeNome", (Object) null)
                .addParameter("planoTitulo", (Object) null)
                .addParameter("tipoExato", (Object) null)
                .addParameter("tipoLike", (Object) null)
                .addParameter("situacaoExato", (Object) null)
                .addParameter("situacaoLike", (Object) null)
                .executeAndFetch(Sessao.class);

            assertNotNull("A grade da agenda não deve ser nula", agenda);
            assertEquals("Deve listar exatamente 1 agendamento", 1, agenda.size());

            Sessao s = agenda.get(0);
            assertEquals("TRATAMENTO", s.getSessaoTipo().name());
            assertEquals("AGENDADA", s.getSituacao().name());

            // Validação do Primeiro Nível: Modalidade e Profissional
            assertNotNull("Deveria ter populado a modalidade", s.getModalidade());
            assertEquals("Pilates Clínico Individualizado", s.getModalidade().getNome());

            assertNotNull("Deveria ter populado o profissional", s.getProfissional());
            assertEquals("Dra. Amanda Rodrigues", s.getProfissional().getNome());

            // Validação do Primeiro Nível: Cliente
            assertNotNull("Deveria ter populado o cliente", s.getCliente());
            assertEquals("Mariana Costa", s.getCliente().getNome());

            // PROVA DO GRAFO DE 3 NÍVEIS (Sessão -> Cliente -> Convenio)
            assertNotNull("O Sql2o deveria ter descido até o terceiro nível e instanciado o Convênio do Cliente",
                    s.getCliente().getConvenio());
            assertEquals("Amil Saúde", s.getCliente().getConvenio().getNome());
        }
    }

    @AfterClass
    public static void tearDown() {
        DataSourceManager.shutdown();
    }
}
