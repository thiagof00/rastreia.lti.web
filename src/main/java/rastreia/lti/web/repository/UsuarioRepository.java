package rastreia.lti.web.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.models.TipoUsuario;
import java.util.Collection;

public interface UsuarioRepository extends CrudRepository<Usuario, Long> {

    @Modifying
    @Query(value = """
            INSERT INTO auditoria_usuarios (ocorrido_em, responsavel_id, usuario_id, acao, detalhes)
            VALUES (CURRENT_TIMESTAMP, :responsavel, :usuario, :acao, :detalhes)
            """, nativeQuery = true)
    void registrarAuditoria(@Param("responsavel") Long responsavel, @Param("usuario") Long usuario,
            @Param("acao") String acao, @Param("detalhes") String detalhes);

    Usuario findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByCpf(String cpf);

    Page<Usuario> findAllByAtivo(boolean ativo, Pageable pageable);

    long countByAtivo(boolean ativo);

    @Query("select count(u) from Usuario u where u.ativo = true and u.tipo_usuario = :tipo")
    long contarAtivosPorTipo(@Param("tipo") TipoUsuario tipo);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByCpfInAndIdNot(Collection<String> cpfs, Long id);

    @Query("""
            select u from Usuario u
            where u.ativo = true and (:tipo is null or u.tipo_usuario = :tipo) and (:busca = '' or
                locate(lower(:busca), lower(concat(coalesce(u.nome, ''), ' ', coalesce(u.sobrenome, '')))) > 0
                or locate(:busca, u.cpf) > 0
                or locate(lower(:busca), lower(u.email)) > 0
            )
            """)
    Page<Usuario> buscarAtivos(@Param("busca") String busca, @Param("tipo") TipoUsuario tipo, Pageable pageable);

    Iterable<Usuario> findAllByClienteIdIsNull();

    Iterable<Usuario> findAllByClienteIdIsNullAndAtivo(boolean ativo);

    @Query("select u from Usuario u where u.cliente is null and u.ativo = true and u.tipo_usuario = :tipo")
    Iterable<Usuario> findDisponiveisPorTipo(@Param("tipo") TipoUsuario tipo);

}
