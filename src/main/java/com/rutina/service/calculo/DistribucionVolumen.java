package com.rutina.service.calculo;

import com.rutina.model.Metodologia;
import com.rutina.model.ParametrosTipo;
import com.rutina.model.VarianteMicro;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Reparto del volumen de un tipo entre microciclos y días (spec §6.1). */
public final class DistribucionVolumen {

    private DistribucionVolumen() {
    }

    public static List<PlanMicro> porMicrociclo(Metodologia m, ParametrosTipo p, int microciclos, char variante)
            throws ParametrosInvalidosException {
        String clave = "" + microciclos + Character.toUpperCase(variante);
        VarianteMicro v = m.variantes().get(clave);
        if (v == null) {
            throw new ParametrosInvalidosException("La variante " + clave + " no existe para " + microciclos + " microciclos.");
        }
        int[] volumenes = Redondeo.mayorResto(p.volumen(), v.volPct());
        List<PlanMicro> res = new ArrayList<>();
        List<String> fuera = new ArrayList<>();
        for (int i = 0; i < microciclos; i++) {
            int imr = p.imr() + v.deltaImr()[i];
            if (!m.ref().containsKey(imr)) fuera.add("el microciclo " + (i + 1) + " queda en " + imr + " %");
            res.add(new PlanMicro(volumenes[i], imr));
        }
        if (!fuera.isEmpty()) {
            throw new ParametrosInvalidosException("Con IMR " + p.imr() + " % y la variante " + clave + ", "
                    + String.join(" y ", fuera) + ": fuera de la tabla de distribución ("
                    + minimo(m) + "–" + maximo(m) + " %).");
        }
        return res;
    }

    /** Fracción del volumen del microciclo para cada día; los días sin el tipo quedan en 0. */
    public static double[] pesosDias(Metodologia m, int dias, Set<Integer> diasConTipo) {
        double[] base = m.diaPct().get(dias);
        double[] res = new double[dias];
        double suma = 0;
        for (int d = 1; d <= dias; d++) {
            if (diasConTipo.contains(d)) suma += base[d - 1];
        }
        if (suma <= 0) return res;
        for (int d = 1; d <= dias; d++) {
            if (diasConTipo.contains(d)) res[d - 1] = base[d - 1] / suma;
        }
        return res;
    }

    /**
     * Reparte las repeticiones por zona de la semana entre los días: siguiendo el orden de intensidad (1 = el más
     * intenso), cada día completa su volumen con las zonas más altas que quedan. Los totales por zona no cambian, así
     * el IMR de la semana es el del microciclo y no aparecen repeticiones pesadas de más.
     *
     * @return repeticiones [día][zona]
     */
    public static int[][] zonasPorDia(int[] zonasSemana, int[] volumenDia, int[] orden) {
        int[] quedan = zonasSemana.clone();
        int[][] res = new int[volumenDia.length][zonasSemana.length];
        Integer[] dias = new Integer[volumenDia.length];
        for (int d = 0; d < dias.length; d++) dias[d] = d;
        Arrays.sort(dias, Comparator.comparingInt((Integer d) -> d < orden.length ? orden[d] : Integer.MAX_VALUE));
        for (int d : dias) {
            int falta = volumenDia[d];
            for (int z = quedan.length - 1; z >= 0 && falta > 0; z--) {
                int toma = Math.min(falta, quedan[z]);
                res[d][z] = toma;
                quedan[z] -= toma;
                falta -= toma;
            }
        }
        return res;
    }

    /** Orden de intensidad para esa cantidad de días; si la tabla no lo tiene, el orden de la semana. */
    public static int[] orden(Metodologia m, int dias) {
        int[] o = m.diaOrden() == null ? null : m.diaOrden().get(dias);
        if (o != null && o.length == dias) return o;
        int[] res = new int[dias];
        for (int d = 0; d < dias; d++) res[d] = d + 1;
        return res;
    }

    private static int minimo(Metodologia m) {
        return m.ref().keySet().stream().mapToInt(Integer::intValue).min().orElse(0);
    }

    private static int maximo(Metodologia m) {
        return m.ref().keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
    }
}
