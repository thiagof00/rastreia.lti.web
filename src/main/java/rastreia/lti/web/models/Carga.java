package rastreia.lti.web.models;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import rastreia.lti.web.models.enums.Status_transporte;

@Entity
@Table(name = "transporte")
public class Carga {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "id_lti", length = 20)
    private String id_lti;

    @Column(name = "origem", length = 20)
    private String origem;

    @Column(name = "destino_final", length = 20)
    private String destino_final;

    @Column(name = "peso_total")
    private Double peso_total;

    @Column(name = "localidade")
    private String localidade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Cliente cliente;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private Status_transporte status;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    @PrePersist
    public void prePersist() {
        this.criadoEm = LocalDateTime.now();
        this.atualizadoEm = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.atualizadoEm = LocalDateTime.now();
    }

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinTable(name = "transporte_invoice", joinColumns = @JoinColumn(name = "id_transporte"), inverseJoinColumns = @JoinColumn(name = "id_invoice", unique = true))
    private Set<Invoice> invoices = new HashSet<>();

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinTable(name = "transporte_nfe", joinColumns = @JoinColumn(name = "id_transporte"), inverseJoinColumns = @JoinColumn(name = "id_nfe", unique = true))
    private Set<Nfe> notas = new HashSet<>();

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinTable(name = "transporte_pedido", joinColumns = @JoinColumn(name = "id_transporte"), inverseJoinColumns = @JoinColumn(name = "id_pedido", unique = true))
    private Set<Po> pos = new HashSet<>();

    @OneToMany(mappedBy = "carga", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EtapaTransporte> etapas = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getId_lti() {
        return id_lti;
    }

    public void setId_lti(String id_lti) {
        this.id_lti = id_lti;
    }

    public String getOrigem() {
        return origem;
    }

    public void setOrigem(String origem) {
        this.origem = origem;
    }

    public String getDestino_final() {
        return destino_final;
    }

    public void setDestino_final(String destino_final) {
        this.destino_final = destino_final;
    }

    public Double getPeso_total() {
        return peso_total;
    }

    public void setPeso_total(Double peso_total) {
        this.peso_total = peso_total;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public void setCliente(Cliente cliente) {
        this.cliente = cliente;
    }

    public Status_transporte getStatus() {
        return status;
    }

    public void setStatus(Status_transporte status) {
        this.status = status;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(LocalDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(LocalDateTime atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

    public String getLocalidade() {
        return localidade;
    }

    public void setLocalidade(String localidade) {
        this.localidade = localidade;
    }

    public Set<Invoice> getInvoices() {
        return invoices;
    }

    public void setInvoices(Set<Invoice> invoices) {
        this.invoices = invoices;
    }

    public Set<Nfe> getNotas() {
        return notas;
    }

    public void setNotas(Set<Nfe> notas) {
        this.notas = notas;
    }

    public Set<Po> getPos() {
        return pos;
    }

    public void setPos(Set<Po> pos) {
        this.pos = pos;
    }

    public void addEtapa(EtapaTransporte etapa) {
        etapas.add(etapa);
        etapa.setCarga(this);
    }

    public List<EtapaTransporte> getEtapas() {
        return etapas;
    }

}
