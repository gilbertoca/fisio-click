package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.Usuario;
import java.time.LocalDate;
import org.apache.click.MockContainer;
import org.apache.click.servlet.MockRequest;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Atalho de acesso na ficha do profissional: "Salvar e criar acesso" grava a
 * ficha e abre a manutenção de usuário com o profissional pré-selecionado;
 * quando já existe conta vinculada, o mesmo botão abre a edição dela (o
 * vínculo é 1:1) — sem duplicar o cadastro clínico no de acesso.
 */
public class ProfissionalEditPageTest {

    private static MockContainer container;

    @BeforeClass
    public static void setUpBeforeClass() {
        String jdbcUrl = "jdbc:h2:mem:fisio_profissional_edit_page_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
        DataSourceManager.initialize(jdbcUrl, "sa", "", "org.h2.Driver");
        DataSourceManager.runMigrations();

        container = new MockContainer("src/main/webapp");
        container.start();

        Usuario admin = new Usuario();
        admin.setId(1);
        admin.setUsername("admin");
        container.getSession().setAttribute(AuthenticatedPage.SESSION_USER, admin);
    }

    @AfterClass
    public static void tearDown() {
        container.stop();
        DataSourceManager.shutdown();
    }

    private static MockRequest novoGet() {
        MockRequest request = new MockRequest();
        request.setMethod("GET");
        request.setSession(container.getSession());
        request.setAttribute("mock_mode_enabled", Boolean.TRUE);
        container.setRequest(request);
        return request;
    }

    @Test
    public void deveSalvarProfissionalEAbriACriacaoDeAcesso() {
        novoGet();
        ProfissionalEditPage page = container.testPage(ProfissionalEditPage.class);
        page.nome.setValue("Dra. Acesso Novo");
        page.cpf.setValue("12312312312");
        page.dtNascimento.setLocalDate(LocalDate.of(1985, 5, 5));
        page.email.setValue("acessonovo@fisioclin.com");
        page.telefone.setValue("8688887777");
        page.registroNumero.setValue("CREFITO-1-F");
        page.registroOrgao.setValue("CREFITO-3");

        page.onSalvarAcessoClick();

        String redirect = page.getRedirect();
        assertNotNull("O atalho deve redirecionar para o acesso.", redirect);
        String prefixo = "usuario-edit.htm?profissionalId=";
        assertTrue("Deveria abrir a criação de usuário com o vínculo: " + redirect,
                redirect.startsWith(prefixo));
        Integer profissionalId = Integer.valueOf(redirect.substring(prefixo.length()).split("&")[0]);
        assertTrue("O nome da ficha deve adiantar o cadastro do acesso: " + redirect,
                redirect.contains("nomeInicial=Dra.+Acesso+Novo"));
        assertTrue("O e-mail da ficha também deve ser levado: " + redirect,
                redirect.contains("emailInicial=acessonovo%40fisioclin.com"));

        try (Connection conn = DataSourceManager.getSql2o().open()) {
            String nome = conn.createQuery(
                    "SELECT nome FROM fisio.profissional WHERE profissional_id = :id")
                    .addParameter("id", profissionalId)
                    .executeScalar(String.class);
            assertEquals("A ficha deve ter sido salva antes do redirecionamento.",
                    "Dra. Acesso Novo", nome);
        }
    }

    @Test
    public void deveAbrirAEdicaoQuandoOProfissionalJaTemAcesso() {
        Integer profissionalId;
        Integer usuarioId;
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            profissionalId = conn.createQuery(
                    "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                    + "VALUES ('Dr. Já Tem Acesso', '55555555555', '1979-09-09', 'jatem@fisioclin.com', '8677777000', 'CREFITO-J', 'CREFITO-3')", true)
                    .executeUpdate().getKey(Integer.class);
            usuarioId = conn.createQuery(
                    "INSERT INTO fisio.usuario (nome, username, email, senha, salt, ativo, profissional_id) "
                    + "VALUES ('Acesso do Dr. Já Tem', 'jatemacesso', 'jatem@fisioclin.com', 'x', 'x', TRUE, :profissionalId)", true)
                    .addParameter("profissionalId", profissionalId)
                    .executeUpdate().getKey(Integer.class);
            conn.commit();
        }

        novoGet();
        container.getRequest().setParameter("id", profissionalId.toString());
        ProfissionalEditPage page = container.testPage(ProfissionalEditPage.class);

        assertEquals("Com conta existente o botão muda de rótulo.",
                "Salvar e abrir acesso", page.salvarAcesso.getLabel());

        page.onSalvarAcessoClick();

        assertEquals("Deveria abrir a conta já vinculada.",
                "usuario-edit.htm?id=" + usuarioId, page.getRedirect());
    }
}
