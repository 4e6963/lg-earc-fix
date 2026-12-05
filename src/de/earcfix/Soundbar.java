package de.earcfix;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.json.JSONObject;

/** Minimal client for the LG soundbar network protocol (port 9741, "temescal"). */
public class Soundbar implements Closeable {
    private static final byte[] KEY = ascii("T^&*J%^7tr~4^%^&I(o%^!jIJ__+a0 k");
    private static final byte[] IV = ascii("'%^Ur7gy$~t+f)%@");

    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;

    public Soundbar(String ip) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(ip, 9741), 2500);
        socket.setSoTimeout(1500);
        in = new DataInputStream(socket.getInputStream());
        out = socket.getOutputStream();
    }

    private static byte[] ascii(String s) {
        try { return s.getBytes("US-ASCII"); } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static byte[] crypt(int mode, byte[] data) throws Exception {
        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(mode, new SecretKeySpec(KEY, "AES"), new IvParameterSpec(IV));
        return c.doFinal(data);
    }

    private void send(JSONObject msg) throws Exception {
        byte[] enc = crypt(Cipher.ENCRYPT_MODE, msg.toString().getBytes("UTF-8"));
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(0x10);
        int n = enc.length;
        b.write((n >>> 24) & 0xff);
        b.write((n >>> 16) & 0xff);
        b.write((n >>> 8) & 0xff);
        b.write(n & 0xff);
        b.write(enc);
        out.write(b.toByteArray());
        out.flush();
    }

    /** Reads one message; throws SocketTimeoutException if nothing arrives in time. */
    private JSONObject read() throws Exception {
        int h;
        while ((h = in.read()) != 0x10) {
            if (h < 0) throw new EOFException("Soundbar hat die Verbindung geschlossen");
        }
        int len = in.readInt();
        if (len <= 0 || len > 1 << 20) throw new IOException("Ungültige Länge " + len);
        byte[] d = new byte[len];
        in.readFully(d);
        if (len % 16 != 0) return new JSONObject();
        return new JSONObject(new String(crypt(Cipher.DECRYPT_MODE, d), "UTF-8"));
    }

    /** Returns the current input number, or -1 if no answer arrived. */
    public int getFunc() throws Exception {
        send(new JSONObject().put("cmd", "get").put("msg", "FUNC_VIEW_INFO"));
        long deadline = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < deadline) {
            JSONObject r;
            try {
                r = read();
            } catch (SocketTimeoutException e) {
                continue;
            }
            if ("FUNC_VIEW_INFO".equals(r.optString("msg"))) {
                JSONObject d = r.optJSONObject("data");
                if (d != null && d.has("i_curr_func")) return d.getInt("i_curr_func");
            }
        }
        return -1;
    }

    public void setFunc(int value) throws Exception {
        send(new JSONObject().put("cmd", "set").put("msg", "FUNC_VIEW_INFO")
                .put("data", new JSONObject().put("i_curr_func", value)));
    }

    @Override
    public void close() {
        try { socket.close(); } catch (Exception ignored) { }
    }
}
