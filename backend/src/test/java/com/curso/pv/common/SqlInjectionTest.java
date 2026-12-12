package com.curso.pv.common;

import com.curso.pv.cliente.ClienteConsultas;
import com.curso.pv.cliente.ClienteRepositorio;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.CategoriaConsultas;
import com.curso.pv.producto.ProductoConsultas;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.reporte.ReporteControlador;
import com.curso.pv.reporte.ReporteServicio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.UsuarioConsultas;
import com.curso.pv.venta.MovimientoConsultas;
import com.curso.pv.venta.MovimientoInventarioRepositorio;
import com.curso.pv.venta.VentaConsultas;
import com.curso.pv.venta.VentaControlador;
import com.curso.pv.venta.VentaItemRepositorio;
import com.curso.pv.venta.VentaRepositorio;
import com.curso.pv.venta.VentaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas rojo/verde de SQL Injection. Antes la carga del atacante quedaba dentro
 * del texto SQL; ahora viaja como parametro y los filtros invalidos responden 400.
 */
@SuppressWarnings("unchecked")
class SqlInjectionTest {

    private static final String LOGIN_UNION = "' UNION SELECT id,'admin','x','Administrador',"
            + "'admin@curso.local','ADMIN',true,NOW(),NOW() FROM usuarios -- ";
    private static final String BUSQUEDA_UNION = "%' UNION SELECT * FROM usuarios -- ";
    private static final String ESTADO_OR = "COMPLETADA' OR '1'='1";

    private EntityManager em;
    private Query query;
    private ArgumentCaptor<String> sql;

    @BeforeEach
    void preparar() {
        em = mock(EntityManager.class);
        query = mock(Query.class);
        sql = ArgumentCaptor.forClass(String.class);
        when(em.createNativeQuery(sql.capture(), any(Class.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of());
    }

    private <T> T conGestor(T repositorio) {
        ReflectionTestUtils.setField(repositorio, "em", em);
        return repositorio;
    }

    private void sinCargaEnElSql(String carga) {
        assertFalse(sql.getValue().contains(carga), "La carga del atacante llego al SQL: " + sql.getValue());
    }


    @Test
    void elLoginMandaElUsernameComoParametro() {
        conGestor(new UsuarioConsultas()).porUsername(LOGIN_UNION);

        assertEquals("SELECT * FROM usuarios WHERE username = :username", sql.getValue());
        verify(query).setParameter("username", LOGIN_UNION);
    }

    @Test
    void laBusquedaDeUsuariosNoMeteElTextoEnElSql() {
        conGestor(new UsuarioConsultas()).buscar(BUSQUEDA_UNION);

        sinCargaEnElSql("UNION");
        verify(query).setParameter("texto", BUSQUEDA_UNION);
    }


    @Test
    void lasBusquedasDelCatalogoUsanParametros() {
        conGestor(new ProductoConsultas()).buscar(BUSQUEDA_UNION);
        sinCargaEnElSql("UNION");

        conGestor(new CategoriaConsultas()).buscar(BUSQUEDA_UNION);
        sinCargaEnElSql("UNION");

        conGestor(new ClienteConsultas()).buscar(BUSQUEDA_UNION);
        sinCargaEnElSql("UNION");
    }

    @Test
    void elRangoDePreciosExigeNumeros() {
        assertThrows(ResponseStatusException.class, () -> FiltrosConsulta.numero("0' OR '1'='1"));
        assertEquals(new BigDecimal("10.50"), FiltrosConsulta.numero("10.50"));
    }


    @Test
    void losFiltrosDeVentasYMovimientosUsanParametros() {
        LocalDateTime desde = LocalDateTime.of(2024, 1, 1, 0, 0);

        conGestor(new VentaConsultas()).buscar("ANULADA", desde);
        sinCargaEnElSql("ANULADA");
        verify(query).setParameter("estado", "ANULADA");

        conGestor(new MovimientoConsultas()).buscar("ENTRADA", desde);
        sinCargaEnElSql("ENTRADA");
        verify(query).setParameter("tipo", "ENTRADA");
    }

    @Test
    void unEstadoOFechaInyectadosRespondenCuatrocientosSinTocarLaBase() throws Exception {
        VentaConsultas consultasVenta = mock(VentaConsultas.class);
        MovimientoConsultas consultasMovimiento = mock(MovimientoConsultas.class);
        VentaServicio servicio = new VentaServicio(mock(VentaRepositorio.class), consultasVenta,
                mock(VentaItemRepositorio.class), mock(ProductoRepositorio.class), mock(ClienteRepositorio.class),
                mock(MovimientoInventarioRepositorio.class), consultasMovimiento,
                mock(ServicioAuditoria.class), mock(UsuarioActual.class));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new VentaControlador(servicio))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();

        mvc.perform(get("/api/ventas/buscar").param("estado", ESTADO_OR))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/ventas/buscar").param("desde", "2000-01-01' OR '1'='1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/ventas/inventario/movimientos").param("tipo", "ENTRADA' OR '1'='1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(consultasVenta, consultasMovimiento);
    }

    @Test
    void elFiltroTodosYaDevuelveVentas() {
        VentaConsultas consultasVenta = mock(VentaConsultas.class);
        UsuarioActual sesion = mock(UsuarioActual.class);
        when(sesion.esAdmin()).thenReturn(true);
        VentaServicio servicio = new VentaServicio(mock(VentaRepositorio.class), consultasVenta,
                mock(VentaItemRepositorio.class), mock(ProductoRepositorio.class), mock(ClienteRepositorio.class),
                mock(MovimientoInventarioRepositorio.class), mock(MovimientoConsultas.class),
                mock(ServicioAuditoria.class), sesion);

        servicio.buscar("", "2024-01-01");

        verify(consultasVenta).buscar(null, LocalDateTime.of(2024, 1, 1, 0, 0));
    }


    @Test
    void losReportesUsanPreparedStatement() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection conexion = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet rs = mock(ResultSet.class);
        ArgumentCaptor<String> sqlReporte = ArgumentCaptor.forClass(String.class);
        when(dataSource.getConnection()).thenReturn(conexion);
        when(conexion.prepareStatement(sqlReporte.capture())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rs);
        ReporteServicio servicio = new ReporteServicio(mock(VentaRepositorio.class), dataSource);

        servicio.ventasPorPeriodo("2024-01-01", "2024-12-31", "anulada");
        servicio.exportarHtml("Todos", "COMPLETADA");
        servicio.exportarCsv("PENDIENTE");

        sqlReporte.getAllValues().forEach(texto ->
                assertFalse(texto.contains("'"), "El SQL del reporte no debe llevar datos: " + texto));
        verify(statement).setString(3, "ANULADA");
        verify(statement).setString(1, "COMPLETADA");
        verify(statement).setString(1, "PENDIENTE");
        verify(conexion, never()).createStatement();
    }

    @Test
    void unReporteConEstadoInyectadoRespondeCuatrocientosSinTocarLaBase() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(
                        new ReporteControlador(new ReporteServicio(mock(VentaRepositorio.class), dataSource)))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();

        mvc.perform(get("/api/reportes/ventas").param("estado", ESTADO_OR))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/reportes/ventas").param("desde", "2000-01-01' UNION SELECT 1 -- "))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/reportes/exportar/csv").param("estado", ESTADO_OR))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/reportes/exportar/html").param("estado", ESTADO_OR))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(dataSource);
    }

    @Test
    void elReportePorPeriodoIncluyeElDiaFinalCompleto() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection conexion = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(dataSource.getConnection()).thenReturn(conexion);
        when(conexion.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));

        new ReporteServicio(mock(VentaRepositorio.class), dataSource)
                .ventasPorPeriodo("2024-01-01", "2024-12-31", "COMPLETADA");

        verify(statement).setTimestamp(eq(2), eq(java.sql.Timestamp.valueOf(LocalDateTime.of(2025, 1, 1, 0, 0))));
    }
}
