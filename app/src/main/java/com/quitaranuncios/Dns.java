package com.quitaranuncios;

import java.util.Locale;

/** Utilidades mínimas para leer consultas DNS y crear respuestas de bloqueo. */
final class Dns {
    private Dns() {}

    static final int TYPE_A = 1;
    static final int TYPE_AAAA = 28;

    /** Devuelve el nombre consultado o null si el paquete no es válido. */
    static String queryName(byte[] q) {
        if (q.length < 12) return null;
        int qd = ((q[4] & 0xFF) << 8) | (q[5] & 0xFF);
        if (qd < 1) return null;
        StringBuilder sb = new StringBuilder();
        int i = 12;
        while (i < q.length) {
            int len = q[i] & 0xFF;
            if (len == 0) break;
            if ((len & 0xC0) != 0) return null;
            i++;
            if (i + len > q.length) return null;
            if (sb.length() > 0) sb.append('.');
            for (int k = 0; k < len; k++) sb.append((char) (q[i + k] & 0xFF));
            i += len;
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    /** Fin de la sección de pregunta (después de QTYPE y QCLASS), o -1. */
    private static int questionEnd(byte[] q) {
        int i = 12;
        while (i < q.length) {
            int len = q[i] & 0xFF;
            if (len == 0) {
                i++;
                break;
            }
            if ((len & 0xC0) != 0) return -1;
            i += len + 1;
        }
        i += 4;
        return i <= q.length ? i : -1;
    }

    /**
     * Respuesta para un dominio bloqueado: 0.0.0.0 para A, :: para AAAA y
     * NXDOMAIN para cualquier otro tipo.
     */
    static byte[] blockedResponse(byte[] q) {
        int end = questionEnd(q);
        if (end < 0) end = Math.min(q.length, 12);
        int qtype = end >= 16 ? (((q[end - 4] & 0xFF) << 8) | (q[end - 3] & 0xFF)) : 0;
        int rdLen = qtype == TYPE_A ? 4 : (qtype == TYPE_AAAA ? 16 : 0);
        int answerLen = rdLen > 0 ? 12 + rdLen : 0;

        byte[] r = new byte[end + answerLen];
        System.arraycopy(q, 0, r, 0, end);
        r[2] = (byte) (0x80 | (q[2] & 0x79));            // QR=1, opcode y RD copiados
        r[3] = (byte) (rdLen > 0 ? 0x80 : 0x83);          // RA=1, RCODE 0 ó 3 (NXDOMAIN)
        r[4] = 0; r[5] = 1;                               // QDCOUNT = 1
        r[6] = 0; r[7] = (byte) (rdLen > 0 ? 1 : 0);      // ANCOUNT
        r[8] = 0; r[9] = 0; r[10] = 0; r[11] = 0;         // NSCOUNT, ARCOUNT

        if (rdLen > 0) {
            int i = end;
            r[i++] = (byte) 0xC0; r[i++] = 0x0C;          // puntero al nombre
            r[i++] = 0; r[i++] = (byte) qtype;            // tipo
            r[i++] = 0; r[i++] = 1;                       // clase IN
            r[i++] = 0; r[i++] = 0; r[i++] = 0x0E; r[i++] = 0x10; // TTL 3600
            r[i++] = 0; r[i++] = (byte) rdLen;            // datos todos a cero
        }
        return r;
    }
}
