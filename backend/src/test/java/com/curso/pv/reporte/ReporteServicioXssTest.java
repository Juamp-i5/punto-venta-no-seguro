package com.curso.pv.reporte;

import com.curso.pv.venta.VentaRepositorio;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.PreparedStatement;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReporteServicioXssTest {

    @Test
    void exportarHtmlEscapaElNombreCliente() throws Exception {
        DataSource dataSource = dataSourceVacio();
        ReporteServicio servicio = new ReporteServicio(mock(VentaRepositorio.class), dataSource);

        String html = servicio.exportarHtml("<img src=x onerror=alert(1)>", "COMPLETADA");

        assertFalse(html.contains("<img"));
        assertTrue(html.contains("&lt;img"));
    }

    @Test
    void exportarHtmlSoportaNombreClienteYEstadoNulos() throws Exception {
        DataSource dataSource = dataSourceVacio();
        ReporteServicio servicio = new ReporteServicio(mock(VentaRepositorio.class), dataSource);

        String html = servicio.exportarHtml(null, null);

        assertTrue(html.contains("cliente="));
        assertTrue(html.contains("estado="));
    }

    private static DataSource dataSourceVacio() throws Exception {
        Connection conexion = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet rs = mock(ResultSet.class);
        when(conexion.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(false);
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(conexion);
        return dataSource;
    }
}
