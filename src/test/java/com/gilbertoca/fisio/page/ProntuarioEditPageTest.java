package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.Prontuario;
import com.gilbertoca.fisio.model.Usuario;
import com.gilbertoca.fisio.service.ProntuarioService;
import org.apache.click.MockContainer;
import org.apache.click.servlet.MockRequest;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Página dedicada do prontuário permanente: GET abre a ficha do cliente e o
 * POST persiste os campos clínicos opcionais (criação sob demanda, RN05).
 */
public class ProntuarioEditPageTest {

    private static MockContainer container;
    private static Integer clienteId;
    private static Integer clienteAtualizarId;
    private static Integer prontuarioAtualizarId;

    @BeforeClass
    public static void setUpBeforeClass() {
        String jdbcUrl = "jdbc:h2:mem:fisio_prontuario_page_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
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
                    + "VALUES ('Paciente Prontuário Page', '12121212121', '1990-05-05', '86999991111', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            clienteAtualizarId = conn.createQuery(
                    "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                    + "VALUES ('Paciente Atualizar', '23232323232', '1991-06-06', '86999992222', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            prontuarioAtualizarId = conn.createQuery(
                    "INSERT INTO fisio.prontuario (cliente_id, alergias) VALUES (:clienteId, 'AAS')", true)
                    .addParameter("clienteId", clienteAtualizarId)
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
    public void deveExibirFichaDoProntuarioNoGet() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setMethod("GET");
        request.setParameter("clienteId", clienteId.toString());
        container.setRequest(request);

        container.testPage(ProntuarioEditPage.class);

        String html = container.getResponse().getDocument();
        assertTrue(html.contains("Prontuário"));
        assertTrue(html.contains("Paciente Prontuário Page"));
        assertTrue(html.contains("Alergias"));
        assertTrue(html.contains("Medicamentos de uso contínuo"));
    }

    @Test
    public void devePersistirCamposClinicosNoPost() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setParameter("form_name", "form");
        request.setParameter("clienteId", clienteId.toString());
        request.setParameter("alergias", "Penicilina");
        request.setParameter("medicamentosUso", "Metformina");
        request.setParameter("comorbidades", "Diabetes tipo 2");
        request.setParameter("historicoCirurgico", "Apendicectomia em 2010");
        request.setParameter("observacoesGerais", "Pratica caminhada 3x por semana");
        request.setParameter("salvar", "Salvar");
        container.setRequest(request);

        container.testPage(ProntuarioEditPage.class);

        Prontuario salvo = new ProntuarioService().getByCliente(clienteId);
        assertNotNull("O prontuário deveria ser criado no primeiro registro clínico.", salvo);
        assertEquals("Penicilina", salvo.getAlergias());
        assertEquals("Metformina", salvo.getMedicamentosUso());
        assertEquals("Diabetes tipo 2", salvo.getComorbidades());
        assertTrue(salvo.temAlertas());
    }

    @Test
    public void deveAtualizarProntuarioExistenteSemDuplicar() {
        MockRequest request = new MockRequest();
        request.setSession(container.getSession());
        request.setParameter("form_name", "form");
        request.setParameter("clienteId", clienteAtualizarId.toString());
        request.setParameter("alergias", "AAS e dipirona");
        request.setParameter("medicamentosUso", "Omeprazol");
        request.setParameter("salvar", "Salvar");
        container.setRequest(request);

        container.testPage(ProntuarioEditPage.class);

        Prontuario atualizado = new ProntuarioService().getByCliente(clienteAtualizarId);
        assertEquals("A edição deve manter o MESMO prontuário do cliente.",
                prontuarioAtualizarId, atualizado.getId());
        assertEquals("AAS e dipirona", atualizado.getAlergias());
        assertEquals("Omeprazol", atualizado.getMedicamentosUso());
    }
}
