package com.rutina.service.calculo;

import com.rutina.model.Metodologia;
import com.rutina.model.ParametrosTipo;
import com.rutina.service.datos.DatosIniciales;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DistribucionVolumenTest {

    private static final Metodologia M = DatosIniciales.metodologia();

    @Test
    void fuerza5A() throws Exception {
        assertEquals(List.of(new PlanMicro(74, 76), new PlanMicro(80, 75), new PlanMicro(91, 74),
                        new PlanMicro(63, 78), new PlanMicro(42, 79)),
                DistribucionVolumen.porMicrociclo(M, new ParametrosTipo(350, 76), 5, 'A'));
    }

    @Test
    void imrFueraDeTabla() {
        var e = assertThrows(ParametrosInvalidosException.class,
                () -> DistribucionVolumen.porMicrociclo(M, new ParametrosTipo(350, 79), 5, 'A'));
        assertTrue(e.getMessage().contains("82"), e.getMessage());
        assertTrue(e.getMessage().contains("microciclo 5"), e.getMessage());
    }

    @Test
    void varianteInexistente() {
        var e = assertThrows(ParametrosInvalidosException.class,
                () -> DistribucionVolumen.porMicrociclo(M, new ParametrosTipo(300, 72), 5, 'C'));
        assertTrue(e.getMessage().contains("5C"), e.getMessage());
    }

    @Test
    void pesosDiasReescalados() {
        assertArrayEquals(new double[]{0.35 / 0.55, 0, 0.20 / 0.55},
                DistribucionVolumen.pesosDias(M, 3, Set.of(1, 3)), 1e-9);
    }

    @Test
    void unSoloDiaSeLlevaTodo() {
        assertArrayEquals(new double[]{0, 0, 1, 0}, DistribucionVolumen.pesosDias(M, 4, Set.of(3)), 1e-9);
    }

    @Test
    void sinDiasTodoCero() {
        assertArrayEquals(new double[]{0, 0, 0}, DistribucionVolumen.pesosDias(M, 3, Set.of()), 1e-9);
    }

    @Test
    void zonasPorDiaLlenaLosDiasMasIntensosConLasZonasMasAltas() {
        // zonas 55…70 (4 valores para simplificar): 5, 5, 4, 6 reps; días de 8, 7 y 5 reps; orden 3 → 1 → 2
        int[][] r = DistribucionVolumen.zonasPorDia(new int[]{5, 5, 4, 6}, new int[]{8, 7, 5}, new int[]{2, 3, 1});
        assertArrayEquals(new int[]{0, 0, 0, 5}, r[2]); // el más intenso: lo más alto
        assertArrayEquals(new int[]{0, 3, 4, 1}, r[0]);
        assertArrayEquals(new int[]{5, 2, 0, 0}, r[1]); // el menos intenso: lo que queda, lo más bajo
    }

    @Test
    void zonasPorDiaNoCambiaLosTotalesNiElVolumenDeCadaDia() {
        var m = com.rutina.service.datos.DatosIniciales.metodologia();
        int[] semana = DistribucionZonas.repsPorZona(m, 137, 75);
        int[] dias = DistribucionZonas.repartirEnDias(137, new double[]{0.20, 0.15, 0.30, 0.10, 0.25});
        int[][] r = DistribucionVolumen.zonasPorDia(semana, dias, DistribucionVolumen.orden(m, 5));
        for (int z = 0; z < semana.length; z++) {
            int suma = 0;
            for (int[] dia : r) suma += dia[z];
            assertEquals(semana[z], suma, "zona " + z);
        }
        for (int d = 0; d < dias.length; d++) assertEquals(dias[d], java.util.Arrays.stream(r[d]).sum(), "día " + d);
    }

    @Test
    void ordenPorDefectoElDeLaSemana() {
        var m = com.rutina.service.datos.DatosIniciales.metodologia();
        assertArrayEquals(new int[]{4, 2, 5, 1, 3}, DistribucionVolumen.orden(m, 5));
        assertArrayEquals(new int[]{1, 2}, DistribucionVolumen.orden(m, 2)); // sin fila en la tabla
    }
}
