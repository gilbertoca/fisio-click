package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.Cliente;
import com.gilbertoca.fisio.model.Modalidade;
import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.Usuario;
import com.gilbertoca.fisio.model.enums.PlanoSituacao;
import com.gilbertoca.fisio.service.PlanoTratamentoService;
import org.apache.click.MockContainer;
import org.apache.click.servlet.MockRequest;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Edição dedicada do plano de tratamento: GET carrega os campos clínicos;
 * POST atualiza título/diagnóstico/objetivos/previstas e encerra pela
 * situação (CONCLUIDO/INTERROMPIDO) gravando a data de fim.
 */
public class PlanoTratamentoEditPageTest {

    private static MockContainer container;
    private static Integer clienteId;
    private static Integer profissionalId;
    private static Integer modalidadeId;
    private static Integer planoAtualizarId;
    private static Integer planoGetId;
    private static Integer planoEncerradoId;

    private static final PlanoTratamentoService planoService = new PlanoTratamentoService();

    @BeforeClass
    public static void setUpBeforeClass() {
        String jdbcUrl = "jdbc:h2:mem:fisio_plano_edit_page_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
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
                    + "VALUES ('Paciente do Plano Edit', '77788899900', '1988-08-08', '86999990000', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            profissionalId = conn.createQuery(
                    "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                    + "VALUES ('Dr. Plano Edit', '88899900011', '1980-03-03', 'planoedit@fisioclin.com', '8688888000', 'CREFITO-0-F', 'CREFITO-3')", true)
                    .executeUpdate().getKey(Integer.class);
            modalidadeId = conn.createQuery(
                    "INSERT INTO fisio.modalidade (nome, valor_base) VALUES ('Fisioterapia Edit', 100.00)", true)
                    .executeUpdate().getKey(Integer.class);
            conn.commit();
        }

        planoGetId = criarPlano("Plano a editar", 10);
        planoAtualizarId = criarPlano("Plano a atualizar", 8);
        planoEncerradoId = criarPlano("Plano já encerrado", 5);
        planoService.encerrar(planoEncerradoId, PlanoSituacao.CONCLUIDO);
    }

    private static Integer criarPlano(String titulo, int previstas) {
        Cliente cliente = new Cliente();
        cliente.setId(clienteId);
        Profissional profissional = new Profissional();
        profissional.setId(profissionalId);
        Modalidade modalidade = new Modalidade();
        modalidade.setId(modalidadeId);

        PlanoTratamento plano = new PlanoTratamento();
        plano.setCliente(cliente);
        plano.setProfissional(profissional);
        plano.setModalidade(modalidade);
        plano.setTitulo(titulo);
        plano.setDiagnosticoFuncional("Diagnóstico inicial");
        plano.setObjetivosTerapeuticos("Objetivos iniciais");
        plano.setSessoesPrevistas(previstas);
        return planoService.criar(plano).getId();
    }

    @AfterClass
    public static void tearDown() {
        container.stop();
        DataSourceManager.shutdown();
    }

    @Test
    public void deveCarregarCamposDoPlanoNoGet() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        request.setParameter("id", planoGetId.toString());
        container.setRequest(request);

        container.testPage(PlanoTratamentoEditPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("HTML: " + html + "\nRedirect: " + container.getResponse().getRedirectUrl(),
                html.contains("Plano a editar"));
        assertTrue(html.contains("Diagnóstico inicial"));
        assertTrue(html.contains("Objetivos iniciais"));
        assertTrue("O formulário de edição deveria estar disponível para plano ativo.",
                html.contains("Sessões previstas"));
    }

    @Test
    public void deveAtualizarCamposEEncerrarPelaSituacaoNoPost() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setParameter("form_name", "form");
        request.setParameter("id", planoAtualizarId.toString());
        request.setParameter("titulo", "Plano editado");
        request.setParameter("diagnosticoFuncional", "Diagnóstico revisado");
        request.setParameter("objetivosTerapeuticos", "Ganho de ADM e força");
        request.setParameter("sessoesPrevistas", "12");
        request.setParameter("situacao", "CONCLUIDO");
        request.setParameter("salvar", "Salvar");
        container.setRequest(request);

        container.testPage(PlanoTratamentoEditPage.class);

        PlanoTratamento atualizado = planoService.get(planoAtualizarId);
        assertEquals("Plano editado", atualizado.getTitulo());
        assertEquals("Diagnóstico revisado", atualizado.getDiagnosticoFuncional());
        assertEquals("Ganho de ADM e força", atualizado.getObjetivosTerapeuticos());
        assertEquals(Integer.valueOf(12), atualizado.getSessoesPrevistas());
        assertEquals(PlanoSituacao.CONCLUIDO, atualizado.getSituacao());
        assertNotNull("O encerramento deve gravar a data de fim.", atualizado.getDtFim());
    }

    @Test
    public void deveBloquearEdicaoDePlanoEncerrado() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        request.setParameter("id", planoEncerradoId.toString());
        container.setRequest(request);

        container.testPage(PlanoTratamentoEditPage.class);

        String html = container.getResponse().getDocument();
        assertTrue("Plano encerrado deve avisar que não pode mais ser alterado.",
                html.contains("já está encerrado"));
        assertFalse("O formulário não deve aparecer para plano encerrado.",
                html.contains("Sessões previstas"));
    }
}
