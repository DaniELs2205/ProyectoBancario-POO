import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.ResultSet;

public class UsuarioDAO {

    
    public void guardar(Usuario usuario, String codigoHash)
            throws SQLException {

        if (usuario == null) {
            throw new IllegalArgumentException(
                "El usuario es obligatorio."
            );
        }

        if (codigoHash == null || codigoHash.isBlank()) {
            throw new IllegalArgumentException(
                "El código protegido es obligatorio."
            );
        }

        String sql = """
            INSERT INTO usuarios
                (nombre_usuario, nombre_completo, codigo_hash)
            VALUES (?, ?, ?)
            """;

        try (Connection conexion = ConexionBD.abrir();
             PreparedStatement consulta =
                     conexion.prepareStatement(sql)) {

            consulta.setString(1, usuario.getNombreUsuario());
            consulta.setString(2, usuario.getNombreCompleto());
            consulta.setString(3, codigoHash);

            consulta.executeUpdate();
        }

    }

    
    public boolean verificarAcceso(String nombreUsuario, String codigo)
            throws SQLException {

        if (nombreUsuario == null || nombreUsuario.isBlank()) {
            return false;
        }

        String sql = """
            SELECT codigo_hash
            FROM usuarios
            WHERE nombre_usuario = ?
            """;

        try (Connection conexion = ConexionBD.abrir();
             PreparedStatement consulta =
                     conexion.prepareStatement(sql)) {

            consulta.setString(1, nombreUsuario.trim());

            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    return false;
                }

                String hashGuardado =
                        resultado.getString("codigo_hash");

                return Seguridad.verificarCodigo(
                    codigo, hashGuardado
                );
            }
        }

    }

    public void cambiarCodigo(
        long usuarioId,
        String codigoActual,
        String codigoNuevo,
        String confirmacion) throws SQLException {

    if (usuarioId <= 0) {
        throw new IllegalArgumentException(
            "El usuario no es válido."
        );
    }

    if (codigoActual == null || codigoActual.isBlank()) {
        throw new IllegalArgumentException(
            "Escribe tu código actual."
        );
    }

    if (codigoNuevo == null || codigoNuevo.isBlank()
            || confirmacion == null || confirmacion.isBlank()) {
        throw new IllegalArgumentException(
            "Escribe y confirma el código nuevo."
        );
    }

    String nuevoNormalizado =
            Usuario.normalizarCodigo(codigoNuevo);

    String confirmacionNormalizada =
            Usuario.normalizarCodigo(confirmacion);

    if (!nuevoNormalizado.equals(confirmacionNormalizada)) {
        throw new IllegalArgumentException(
            "El código nuevo y su confirmación no coinciden."
        );
    }

    String buscar = """
        SELECT codigo_hash
        FROM usuarios
        WHERE id = ?
        """;

    String actualizar = """
        UPDATE usuarios
        SET codigo_hash = ?
        WHERE id = ?
          AND BINARY codigo_hash = BINARY ?
        """;

    try (Connection conexion = ConexionBD.abrir()) {
        String hashAnterior;

        try (PreparedStatement consulta =
                conexion.prepareStatement(buscar)) {

            consulta.setLong(1, usuarioId);

            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    throw new IllegalArgumentException(
                        "El usuario ya no existe."
                    );
                }

                hashAnterior = resultado.getString("codigo_hash");
            }
        }

        if (!Seguridad.verificarCodigo(
                codigoActual, hashAnterior)) {

            throw new IllegalArgumentException(
                "El código actual es incorrecto."
            );
        }

        if (Seguridad.verificarCodigo(
                nuevoNormalizado, hashAnterior)) {

            throw new IllegalArgumentException(
                "El código nuevo debe ser diferente del actual."
            );
        }

        String hashNuevo =
                Seguridad.protegerCodigo(nuevoNormalizado);

        try (PreparedStatement consulta =
                conexion.prepareStatement(actualizar)) {

            consulta.setString(1, hashNuevo);
            consulta.setLong(2, usuarioId);
            consulta.setString(3, hashAnterior);

            int filasActualizadas = consulta.executeUpdate();

            if (filasActualizadas != 1) {
                throw new IllegalArgumentException(
                    "El usuario o su código cambió durante el proceso."
                    + "\nVuelve a iniciar sesión antes de intentarlo."
                );
            }
        }
    }
}

} 