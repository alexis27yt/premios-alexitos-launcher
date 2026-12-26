package com.premiosalexitos.lanzador;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Escritor mínimo de NBT (sin comprimir) para servers.dat. */
final class Nbt {
    static final class Compuesto {
        final Map<String, Object> v = new LinkedHashMap<>();
        Compuesto texto(String k, String s) { v.put(k, s); return this; }
        Compuesto byteVal(String k, byte b) { v.put(k, b); return this; }
        Compuesto lista(String k, List<Compuesto> l) { v.put(k, new ArrayList<>(l)); return this; }
    }

    static byte[] escribir(Compuesto raiz) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(b);
        o.writeByte(10);
        o.writeUTF("");
        cuerpo(o, raiz);
        o.flush();
        return b.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static void cuerpo(DataOutputStream o, Compuesto c) throws IOException {
        for (var e : c.v.entrySet()) {
            Object x = e.getValue();
            if (x instanceof String s) { o.writeByte(8); o.writeUTF(e.getKey()); o.writeUTF(s); }
            else if (x instanceof Byte by) { o.writeByte(1); o.writeUTF(e.getKey()); o.writeByte(by); }
            else if (x instanceof List<?> l) {
                o.writeByte(9); o.writeUTF(e.getKey());
                o.writeByte(10); o.writeInt(l.size());
                for (Object y : l) cuerpo(o, (Compuesto) y);
            }
        }
        o.writeByte(0);
    }

    private Nbt() {}
}
