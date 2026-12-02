package rastreia.lti.web.controllers;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.Usuario;

@RestController
@PropertySource("classpath:application-diagnostico.properties")
public class DiagnosticoController {
    private final DataSource banco;
    private final String versao;

    public DiagnosticoController(DataSource banco, @Value("${rastreia.diagnostico.versao}") String versao) {
        this.banco = banco;
        this.versao = versao.startsWith("@") ? "Indisponível nesta execução" : versao;
    }

    @GetMapping("/relatorios/diagnostico")
    public ResponseEntity<Diagnostico> consultar(
            @RequestAttribute(name = "usuarioLogado", required = false) Usuario usuarioLogado) {
        if (usuarioLogado == null || !Boolean.TRUE.equals(usuarioLogado.getAtivo())
                || usuarioLogado.getTipo_usuario() != TipoUsuario.DEV) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Diagnostico(versao, bancoDisponivel()));
    }

    private boolean bancoDisponivel() {
        try (var conexao = banco.getConnection()) {
            return conexao.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    public record Diagnostico(String versao, boolean bancoDisponivel) {}
}
