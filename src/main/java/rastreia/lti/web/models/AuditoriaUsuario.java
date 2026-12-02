package rastreia.lti.web.models;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "auditoria_usuarios")
public class AuditoriaUsuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ocorrido_em", nullable = false)
    private LocalDateTime ocorridoEm;

    @Column(name = "responsavel_id", nullable = false)
    private Long responsavelId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 20)
    private String acao;

    @Column(nullable = false, length = 255)
    private String detalhes;

    protected AuditoriaUsuario() {}

    public Long getId() { return id; }
    public LocalDateTime getOcorridoEm() { return ocorridoEm; }
    public Long getResponsavelId() { return responsavelId; }
    public Long getUsuarioId() { return usuarioId; }
    public String getAcao() { return acao; }
    public String getDetalhes() { return detalhes; }
}
