package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.Usuario;
import com.gilbertoca.fisio.model.enums.SessaoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoTipo;
import com.gilbertoca.fisio.service.PlanoTratamentoService;
import com.gilbertoca.fisio.service.SessaoService;
import java.time.LocalDate;
import java.util.List;
import org.apache.click.MockContainer;
import org.apache.click.servlet.MockRequest;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Tela de agendamento em lote do plano: abre com o contexto travado
 * (cliente/profissional/modalidade/plano), gera a recorrência semanal no POST
 * e respeita o saldo do pacote.
 */
public class PlanoAgendamentoPageTest {

    private static MockContainer container;
    private static Integer clienteId;
    private static Integer planoId;
    private static Integer planoCurtoId;

    @BeforeClass
    public static void setUpBeforeClass() {
        String jdbcUrl = "jdbc:h2:mem:fisio_plano_agendamento_page_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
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
                    + "VALUES ('Paciente Agendamento', '51515151515', '1985-07-07', '86999993333', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);

            Integer profissionalId = conn.createQuery(
                    "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                    + "VALUES ('Dra. Agendamento', '61616161616', '1981-09-09', 'agendamento@fisioclin.com', '8688888333', 'CREFITO-33-G', 'CREFITO-3')", true)
                    .executeUpdate().getKey(Integer.class);

            Integer modalidadeId = conn.createQuery(
                    "INSERT INTO fisio.modalidade (nome, duracao_minutos, valor_base, capacidade_simultanea) "
                    + "VALUES ('Fisioterapia Agendamento', 50, 130.00, 1)", true)
                    .executeUpdate().getKey(Integer.class);

            Integer prontuarioId = conn.createQuery(
                    "INSERT INTO fisio.prontuario (cliente_id, comorbidades) "
                    + "VALUES (:clienteId, 'Hipertensão')", true)
                    .addParameter("clienteId", clienteId)
                    .executeUpdate().getKey(Integer.class);

            planoId = conn.createQuery(
                    "INSERT INTO fisio.plano_tratamento (prontuario_id, profissional_id, modalidade_id, titulo, "
                    + "diagnostico_funcional, objetivos_terapeuticos, sessoes_previstas, dt_inicio, plano_situacao) "
                    + "VALUES (:prontuarioId, :profissionalId, :modalidadeId, 'Pacote de dez sessões', "
                    + "'Déficit de mobilidade', 'Recuperar amplitude', 10, CURRENT_DATE, 'ATIVO')", true)
                    .addParameter("prontuarioId", prontuarioId)
                    .addParameter("profissionalId", profissionalId)
                    .addParameter("modalidadeId", modalidadeId)
                    .executeUpdate().getKey(Integer.class);

            planoCurtoId = conn.createQuery(
                    "INSERT INTO fisio.plano_tratamento (prontuario_id, profissional_id, modalidade_id, titulo, "
                    + "diagnostico_funcional, sessoes_previstas, dt_inicio, plano_situacao) "
                    + "VALUES (:prontuarioId, :profissionalId, :modalidadeId, 'Pacote curto', "
                    + "'Diagnóstico do pacote curto', 2, CURRENT_DATE, 'ATIVO')", true)
                    .addParameter("prontuarioId", prontuarioId)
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
    public void deveExibirContextoDoPlanoNoGet() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        request.setParameter("planoId", planoId.toString());
        container.setRequest(request);

        container.testPage(PlanoAgendamentoPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("O título do plano deveria aparecer.", html.contains("Pacote de dez sessões"));
        assertTrue("O cliente travado do plano deveria aparecer.", html.contains("Paciente Agendamento"));
        assertTrue("O saldo disponível deveria aparecer.", html.contains("Disponível para agendar"));
        assertTrue("O formulário de recorrência deveria renderizar.",
                html.contains("name=\"inicio\"") && html.contains("name=\"quantidade\"")
                        && html.contains("name=\"seg\""));
    }

    @Test
    public void deveAgendarRecorrenciaSemanalNoPost() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("POST");
        request.setParameter("form_name", "form");
        request.setParameter("planoId", planoId.toString());
        request.setParameter("inicio", "04/01/2027"); // segunda-feira
        request.setParameter("horario", "18:00");
        request.setParameter("quantidade", "4");
        request.setParameter("seg", "on");
        request.setParameter("qua", "on");
        request.setParameter("pagamentoOrigem", "PARTICULAR");
        request.setParameter("agendar", "Agendar sessões");
        container.setRequest(request);

        container.testPage(PlanoAgendamentoPage.class);

        assertEquals("O sucesso deveria voltar ao painel do cliente.",
                "/mock/cliente-sessao-view.htm?id=" + clienteId,
                container.getResponse().getRedirectUrl());

        PlanoTratamento plano = new PlanoTratamentoService().get(planoId);
        assertEquals(4, plano.getSessoesAgendadas().intValue());
        assertEquals("10 previstas - 4 agendadas.", 6, plano.getSaldoParaAgendar().intValue());

        List<Sessao> sessoes = new SessaoService().listarPorCliente(clienteId).stream()
                .filter(s -> planoId.equals(s.getPlanoId()))
                .toList();
        assertEquals(4, sessoes.size());
        assertEquals("Segundas e quartas a partir de 04/01/2027.",
                List.of(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 6),
                        LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 13)),
                sessoes.stream().map(s -> s.getDataHoraInicio().toLocalDate()).sorted().toList());
        assertTrue("As sessões nascem como tratamento agendado.",
                sessoes.stream().allMatch(s -> s.getSituacao() == SessaoSituacao.AGENDADA
                        && s.getSessaoTipo() == SessaoTipo.TRATAMENTO));
    }

    @Test
    public void deveRecusarLoteAcimaDoSaldoDoPlanoNaTela() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("POST");
        request.setParameter("form_name", "form");
        request.setParameter("planoId", planoCurtoId.toString());
        request.setParameter("inicio", "04/01/2027");
        request.setParameter("horario", "19:00");
        request.setParameter("quantidade", "3");
        request.setParameter("seg", "on");
        request.setParameter("pagamentoOrigem", "PARTICULAR");
        request.setParameter("agendar", "Agendar sessões");
        container.setRequest(request);

        container.testPage(PlanoAgendamentoPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("A tela deveria avisar o saldo insuficiente.", html.contains("apenas 2"));
        assertEquals("Nenhuma sessão pode ser gravada quando o lote excede o saldo.",
                0, new PlanoTratamentoService().get(planoCurtoId).getSessoesAgendadas().intValue());
    }
}
