package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.Usuario;
import com.gilbertoca.fisio.service.PlanoTratamentoService;
import com.gilbertoca.fisio.service.SessaoService;
import org.apache.click.MockContainer;
import org.apache.click.servlet.MockRequest;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Contexto clínico da sala de atendimento: banner do prontuário permanente e
 * bloco do plano de tratamento. No TRATAMENTO o plano é somente leitura; na
 * AVALIAÇÃO os campos do plano voltam editáveis no formulário (RN01/RN02).
 */
public class SessaoAtendimentoPlanoPageTest {

    private static MockContainer container;
    private static Integer sessaoTratamentoId;
    private static Integer sessaoAvaliacaoId;
    private static Integer sessaoAvaliacaoFinalizarId;
    private static Integer clienteId;
    private static Integer profissionalId;
    private static Integer modalidadeId;

    @BeforeClass
    public static void setUpBeforeClass() {
        String jdbcUrl = "jdbc:h2:mem:fisio_sala_plano_page_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
        DataSourceManager.initialize(jdbcUrl, "sa", "", "org.h2.Driver");
        DataSourceManager.runMigrations();

        container = new MockContainer("src/main/webapp");
        container.start();

        Usuario admin = new Usuario();
        admin.setId(1);
        admin.setUsername("admin");
        container.getSession().setAttribute(AuthenticatedPage.SESSION_USER, admin);

        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            clienteId = conn.createQuery(
                    "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                    + "VALUES ('Paciente Contexto', '31313131313', '1988-08-08', '86999992222', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);

            profissionalId = conn.createQuery(
                    "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                    + "VALUES ('Dr. Contexto', '41414141414', '1980-04-04', 'contexto@fisioclin.com', '8688888222', 'CREFITO-22-F', 'CREFITO-3')", true)
                    .executeUpdate().getKey(Integer.class);

            modalidadeId = conn.createQuery(
                    "INSERT INTO fisio.modalidade (nome, duracao_minutos, valor_base, capacidade_simultanea) "
                    + "VALUES ('Fisioterapia Contexto', 50, 120.00, 1)", true)
                    .executeUpdate().getKey(Integer.class);

            Integer prontuarioId = conn.createQuery(
                    "INSERT INTO fisio.prontuario (cliente_id, alergias, comorbidades) "
                    + "VALUES (:clienteId, 'Látex', 'Hipertensão')", true)
                    .addParameter("clienteId", clienteId)
                    .executeUpdate().getKey(Integer.class);

            Integer planoId = conn.createQuery(
                    "INSERT INTO fisio.plano_tratamento (prontuario_id, profissional_id, modalidade_id, titulo, "
                    + "diagnostico_funcional, objetivos_terapeuticos, sessoes_previstas, dt_inicio, plano_situacao) "
                    + "VALUES (:prontuarioId, :profissionalId, :modalidadeId, 'Lombalgia crônica', "
                    + "'Déficit de mobilidade lombar', 'Ganhar amplitude e força', 10, CURRENT_DATE, 'ATIVO')", true)
                    .addParameter("prontuarioId", prontuarioId)
                    .addParameter("profissionalId", profissionalId)
                    .addParameter("modalidadeId", modalidadeId)
                    .executeUpdate().getKey(Integer.class);

            sessaoTratamentoId = conn.createQuery(
                    "INSERT INTO fisio.sessao (cliente_id, profissional_id, modalidade_id, plano_id, dt_hora_inicio, dt_hora_fim, sessao_tipo, pagamento_origem, sessao_situacao) "
                    + "VALUES (:clienteId, :profissionalId, :modalidadeId, :planoId, '2026-03-10 08:00:00', '2026-03-10 08:50:00', 'TRATAMENTO', 'PARTICULAR', 'EM_ANDAMENTO')", true)
                    .addParameter("clienteId", clienteId)
                    .addParameter("profissionalId", profissionalId)
                    .addParameter("modalidadeId", modalidadeId)
                    .addParameter("planoId", planoId)
                    .executeUpdate().getKey(Integer.class);

            sessaoAvaliacaoId = conn.createQuery(
                    "INSERT INTO fisio.sessao (cliente_id, profissional_id, modalidade_id, dt_hora_inicio, dt_hora_fim, sessao_tipo, pagamento_origem, sessao_situacao) "
                    + "VALUES (:clienteId, :profissionalId, :modalidadeId, '2026-03-11 09:00:00', '2026-03-11 09:50:00', 'AVALIACAO', 'PARTICULAR', 'AGENDADA')", true)
                    .addParameter("clienteId", clienteId)
                    .addParameter("profissionalId", profissionalId)
                    .addParameter("modalidadeId", modalidadeId)
                    .executeUpdate().getKey(Integer.class);

            sessaoAvaliacaoFinalizarId = conn.createQuery(
                    "INSERT INTO fisio.sessao (cliente_id, profissional_id, modalidade_id, dt_hora_inicio, dt_hora_fim, sessao_tipo, pagamento_origem, sessao_situacao) "
                    + "VALUES (:clienteId, :profissionalId, :modalidadeId, '2026-03-12 10:00:00', '2026-03-12 10:50:00', 'AVALIACAO', 'PARTICULAR', 'AGENDADA')", true)
                    .addParameter("clienteId", clienteId)
                    .addParameter("profissionalId", profissionalId)
                    .addParameter("modalidadeId", modalidadeId)
                    .executeUpdate().getKey(Integer.class);

            conn.commit();
        }
    }

    @AfterClass
    public static void tearDown() {
        container.stop();
        DataSourceManager.shutdown();
    }

    @Test
    public void deveExibirBannerDoProntuarioEPlanoSomenteLeituraNoTratamento() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        request.setParameter("id", sessaoTratamentoId.toString());
        request.setParameter("editar", "true");
        container.setRequest(request);

        container.testPage(SessaoAtendimentoEditPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("O banner do prontuário deveria exibir as alergias.",
                html.contains("Prontuário — alertas clínicos") && html.contains("Látex"));
        assertTrue("O plano do ciclo deveria aparecer em modo somente leitura.",
                html.contains("Lombalgia crônica") && html.contains("Déficit de mobilidade lombar"));
        assertFalse("No TRATAMENTO o plano não é editável (sem inputs do plano).",
                html.contains("name=\"planoDiagnostico\""));
    }

    @Test
    public void deveExibirCamposEditaveisDoPlanoNaAvaliacao() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        request.setParameter("id", sessaoAvaliacaoId.toString());
        request.setParameter("editar", "true");
        container.setRequest(request);

        container.testPage(SessaoAtendimentoEditPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("Na AVALIAÇÃO o plano é aberto para preenchimento.",
                html.contains("name=\"planoTitulo\"")
                && html.contains("name=\"planoDiagnostico\"")
                && html.contains("name=\"planoSessoesPrevistas\""));
    }

    @Test
    public void deveCriarPlanoNoPostDaAvaliacao() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setParameter("form_name", "form");
        request.setParameter("id", sessaoAvaliacaoId.toString());
        request.setParameter("planoTitulo", "Ciclo novo");
        request.setParameter("planoDiagnostico", "Diagnóstico do ciclo");
        request.setParameter("planoObjetivos", "Reduzir dor e ganhar mobilidade");
        request.setParameter("planoSessoesPrevistas", "10");
        request.setParameter("registroConduta", "Conduta inicial registrada");
        request.setParameter("salvar", "Salvar Anotações");
        container.setRequest(request);

        container.testPage(SessaoAtendimentoEditPage.class);

        Sessao sessao = new SessaoService().get(sessaoAvaliacaoId);
        assertNotNull("A AVALIAÇÃO deveria criar e vincular o plano no Salvar.",
                sessao.getPlanoId());
        PlanoTratamento plano = new PlanoTratamentoService().get(sessao.getPlanoId());
        assertEquals("Ciclo novo", plano.getTitulo());
        assertEquals("Diagnóstico do ciclo", plano.getDiagnosticoFuncional());
        assertEquals(10, plano.getSessoesPrevistas().intValue());
    }

    @Test
    public void deveFinalizarAvaliacaoCriandoPlanoComDiagnostico() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setParameter("form_name", "form");
        request.setParameter("id", sessaoAvaliacaoFinalizarId.toString());
        request.setParameter("planoTitulo", "Ciclo da alta");
        request.setParameter("planoDiagnostico", "Diagnóstico que libera a conclusão");
        request.setParameter("planoSessoesPrevistas", "8");
        request.setParameter("registroConduta", "Conduta da avaliação");
        request.setParameter("finalizar", "Finalizar Atendimento");
        container.setRequest(request);

        container.testPage(SessaoAtendimentoEditPage.class);

        Sessao sessao = new SessaoService().get(sessaoAvaliacaoFinalizarId);
        assertEquals("A AVALIAÇÃO com plano e diagnóstico deve concluir.", "REALIZADA",
                sessao.getSituacao().name());
        assertNotNull(sessao.getPlanoId());
        assertEquals("Diagnóstico que libera a conclusão",
                new PlanoTratamentoService().get(sessao.getPlanoId()).getDiagnosticoFuncional());
    }
}
