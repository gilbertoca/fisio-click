package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.Usuario;
import com.gilbertoca.fisio.service.ProfissionalService;
import com.gilbertoca.fisio.service.UsuarioService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.apache.click.control.*;
import org.apache.click.extras.control.LocalDateField;
import org.apache.click.util.Bindable;

public class ProfissionalEditPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    private final HiddenField idField = new HiddenField("id", Integer.class);
    @Bindable protected Integer id;
    private final Form form = new Form("form");
    // Campos em escopo de pacote: o teste da tela os aciona direto
    // (padrão UsuarioEditPageTest).
    final TextField nome;
    final TextField cpf;
    final LocalDateField dtNascimento;
    final TextField email;
    final TextField telefone;
    final TextField registroNumero;
    final TextField registroOrgao;
    /** Atalho pós-cadastro: salva a ficha e abre (ou cria) o acesso. */
    final Submit salvarAcesso;
    private final ProfissionalService profissionalService = new ProfissionalService();
    private final UsuarioService usuarioService = new UsuarioService();

    public ProfissionalEditPage() {
        form.setNoLayout(true);

        nome = new TextField("nome", "Nome Completo:", true);
        // Foco no primeiro campo ao abrir (Field.setFocus renderiza o
        // atributo nativo autofocus — sem JavaScript).
        nome.setFocus(true);
        cpf = new TextField("cpf", "CPF (Somente Números):", true);
        dtNascimento = new LocalDateField("dtNascimento", "Data de Nascimento:", true);
        email = new TextField("email", "Email:", false);
        telefone = new TextField("telefone", "Telefone/Celular:", true);
        registroNumero = new TextField("registroNumero", "Número do Registro:", true);
        registroOrgao = new TextField("registroOrgao", "Órgão do Registro:", true);

        form.add(idField);
        form.add(nome);
        form.add(cpf);
        form.add(dtNascimento);
        form.add(email);
        form.add(telefone);
        form.add(registroNumero);
        form.add(registroOrgao);
        form.add(new Submit("save", "Salvar", this, "onSaveClick"));
        salvarAcesso = new Submit("salvarAcesso", "Salvar e criar acesso", this, "onSalvarAcessoClick");
        form.add(salvarAcesso);
        form.add(new Submit("cancel", "Cancelar", this, "onCancelClick"));
        addControl(form);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Profissional Edit");
        // Só quem gerencia usuários enxerga o atalho de acesso. O gate da
        // UsuarioEditPage continua valendo — esconder é UX, não segurança.
        if (!temPermissao("usuario:adicionar") && !temPermissao("usuario:editar")) {
            removeControl(salvarAcesso);
        }
    }

    @Override
    public void onGet() {
        if (id != null) {
            Profissional profissional = profissionalService.get(id);
            if (profissional != null) {
                form.copyFrom(profissional);
                // Profissional já tem login: o botão leva para a edição da
                // conta em vez de tentar criar outra (o vínculo é 1:1).
                Usuario vinculado = usuarioService.getByProfissional(id);
                if (vinculado != null && vinculado.getId() != null) {
                    salvarAcesso.setLabel("Salvar e abrir acesso");
                }
            }
        }
    }

    public boolean onSaveClick() {
        if (salvar() == null) {
            return true;
        }
        setRedirect(ProfissionalViewPage.class);
        return false;
    }

    /**
     * Salva a ficha e segue direto para o acesso do profissional: cria a
     * conta já com o vínculo pré-selecionado ou abre a conta existente.
     */
    public boolean onSalvarAcessoClick() {
        // URL forjada por quem não gerencia usuários: cai no save normal
        // (a permissão do próprio profissional é o gate desta página).
        if (!temPermissao("usuario:adicionar") && !temPermissao("usuario:editar")) {
            return onSaveClick();
        }
        Integer profissionalSalvoId = salvar();
        if (profissionalSalvoId == null) {
            return true;
        }
        Usuario vinculado = usuarioService.getByProfissional(profissionalSalvoId);
        if (vinculado != null && vinculado.getId() != null) {
            setRedirect("usuario-edit.htm?id=" + vinculado.getId());
        } else {
            // Leva nome e e-mail da ficha para adiantar o cadastro do
            // acesso. Parâmetros com nomes próprios ("*Inicial") para não
            // colidir com os campos do formulário de usuário.
            StringBuilder destino = new StringBuilder("usuario-edit.htm?profissionalId=")
                    .append(profissionalSalvoId);
            if (nome.getValue() != null && !nome.getValue().isBlank()) {
                destino.append("&nomeInicial=")
                        .append(URLEncoder.encode(nome.getValue().trim(), StandardCharsets.UTF_8));
            }
            if (email.getValue() != null && !email.getValue().isBlank()) {
                destino.append("&emailInicial=")
                        .append(URLEncoder.encode(email.getValue().trim(), StandardCharsets.UTF_8));
            }
            setRedirect(destino.toString());
        }
        return false;
    }

    /** Grava a ficha (novo/edição); devolve o id ou null quando há erro. */
    private Integer salvar() {
        if (!form.isValid()) {
            return null;
        }
        if (id != null) {
            Profissional profissional = profissionalService.get(id);
            if (profissional == null) {
                form.setError("Profissional informado não existe mais.");
                return null;
            }
            form.copyTo(profissional);
            profissionalService.update(profissional);
            return profissional.getId();
        }
        Profissional profissional = new Profissional();
        form.copyTo(profissional);
        return profissionalService.create(profissional);
    }

    public boolean onCancelClick() {
        setRedirect(ProfissionalViewPage.class);
        return false;
    }

    /**
     * Permissões exigidas (AuthenticatedPage, any-of) — Fase 3: o gate de
     * acesso à página segue a matriz de permissões do módulo de segurança.
     */
    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "profissional:adicionar", "profissional:editar" };
    }
}
