package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.Usuario;
import org.apache.click.MockContainer;
import org.apache.click.servlet.MockRequest;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Minha agenda: o profissional logado vê apenas as sessões dele no dia ou na
 * semana pedida; usuário sem vínculo profissional recebe o atalho para a
 * agenda completa.
 */
public class MinhaAgendaPageTest {

    private static MockContainer container;
    private static Integer profissionalId;
    private static Integer clienteDiaId;
    private static Integer clienteSemanaId;
    private static Integer clienteForaId;
    private static Integer sessaoDiaId;
    private static Integer sessaoSemanaId;
    private static Integer sessaoForaId;
    private static Integer modalidadeId;

    @BeforeClass
    public static void setUpBeforeClass() {
        String jdbcUrl = "jdbc:h2:mem:fisio_minha_agenda_page_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
        DataSourceManager.initialize(jdbcUrl, "sa", "", "org.h2.Driver");
        DataSourceManager.runMigrations();

        container = new MockContainer("src/main/webapp");
        container.start();

        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            profissionalId = conn.createQuery(
                    "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                    + "VALUES ('Dra. Minha Agenda', '10101010101', '1985-05-05', 'agenda@fisioclin.com', '8677777000', 'CREFITO-9-F', 'CREFITO-3')", true)
                    .executeUpdate().getKey(Integer.class);
            modalidadeId = conn.createQuery(
                    "INSERT INTO fisio.modalidade (nome, valor_base) VALUES ('Pilates Agenda', 90.00)", true)
                    .executeUpdate().getKey(Integer.class);

            clienteDiaId = criarCliente(conn, "Cliente do Dia", "11111111111");
            clienteSemanaId = criarCliente(conn, "Cliente da Semana", "22222222222");
            clienteForaId = criarCliente(conn, "Cliente Fora", "33333333333");

            sessaoDiaId = criarSessao(conn, clienteDiaId, "2026-03-10 09:00:00", "2026-03-10 09:50:00");
            sessaoSemanaId = criarSessao(conn, clienteSemanaId, "2026-03-12 10:00:00", "2026-03-12 10:50:00");
            sessaoForaId = criarSessao(conn, clienteForaId, "2026-03-20 11:00:00", "2026-03-20 11:50:00");
            conn.commit();
        }
    }

    private static Integer criarCliente(Connection conn, String nome, String cpf) {
        return conn.createQuery(
                "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                + "VALUES (:nome, :cpf, '1990-01-01', '86999990000', 'ATIVO')", true)
                .addParameter("nome", nome)
                .addParameter("cpf", cpf)
                .executeUpdate().getKey(Integer.class);
    }

    private static Integer criarSessao(Connection conn, Integer clienteId, String inicio, String fim) {
        return conn.createQuery(
                "INSERT INTO fisio.sessao (cliente_id, profissional_id, modalidade_id, dt_hora_inicio, dt_hora_fim, "
                + "sessao_tipo, pagamento_origem, sessao_situacao) "
                + "VALUES (:clienteId, :profissionalId, :modalidadeId, :inicio, :fim, "
                + "'TRATAMENTO', 'PARTICULAR', 'AGENDADA')", true)
                .addParameter("clienteId", clienteId)
                .addParameter("profissionalId", profissionalId)
                .addParameter("modalidadeId", modalidadeId)
                .addParameter("inicio", inicio)
                .addParameter("fim", fim)
                .executeUpdate().getKey(Integer.class);
    }

    @AfterClass
    public static void tearDown() {
        container.stop();
        DataSourceManager.shutdown();
    }

    private static void autenticarComProfissional() {
        Profissional profissional = new Profissional();
        profissional.setId(profissionalId);
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setUsername("admin");
        usuario.setProfissional(profissional);
        container.getSession().setAttribute(AuthenticatedPage.SESSION_USER, usuario);
    }

    private static MockRequest request(String data, String periodo) {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        if (data != null) {
            request.setParameter("data", data);
        }
        if (periodo != null) {
            request.setParameter("periodo", periodo);
        }
        container.setRequest(request);
        return request;
    }

    @Test
    public void deveMostrarSomenteAsSessoesDoDia() {
        autenticarComProfissional();
        request("2026-03-10", "dia");
        container.testPage(MinhaAgendaPage.class);

        String html = container.getResponse().getDocument();
        assertTrue(html.contains("Cliente do Dia"));
        assertTrue(html.contains("sessao-atendimento-edit.htm?id=" + sessaoDiaId));
        assertFalse("Sessão de outro dia não pode aparecer na visão diária.",
                html.contains("Cliente da Semana"));
        assertFalse(html.contains("Cliente Fora"));
        assertFalse(html.contains("sessao-atendimento-edit.htm?id=" + sessaoForaId));
    }

    @Test
    public void deveMostrarASemanaInteiraSemOsDiasDeFora() {
        autenticarComProfissional();
        request("2026-03-10", "semana");
        container.testPage(MinhaAgendaPage.class);

        String html = container.getResponse().getDocument();
        assertTrue(html.contains("Cliente do Dia"));
        assertTrue(html.contains("Cliente da Semana"));
        assertTrue(html.contains("sessao-atendimento-edit.htm?id=" + sessaoSemanaId));
        assertFalse("A semana de 09/03 a 15/03 não inclui o dia 20/03.",
                html.contains("Cliente Fora"));
    }

    @Test
    public void deveApontarParaAgendaCompletaQuandoUsuarioNaoTemProfissional() {
        Usuario admin = new Usuario();
        admin.setId(1);
        admin.setUsername("admin");
        container.getSession().setAttribute(AuthenticatedPage.SESSION_USER, admin);

        request(null, null);
        container.testPage(MinhaAgendaPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("Usuário sem vínculo deve ver o aviso.",
                html.contains("não está vinculado a um profissional"));
        assertTrue("Deve oferecer o atalho para a agenda completa.",
                html.contains("sessao-atendimento-view.htm"));
    }
}
