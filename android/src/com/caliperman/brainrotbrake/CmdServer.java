package com.caliperman.brainrotbrake;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Localhost-only HTTP server (127.0.0.1:18766). Port differs from
 *  ScrollPad (18765) so both companions can run side by side.
 *  pkjs in the Pebble app calls GET /cmd?c=brake_status|brake_unlock. */
public final class CmdServer {
    private static final String TAG = "BrainrotBrake";
    public static final int PORT = 18766;
    private static volatile boolean started;
    private static Context appContext;

    private CmdServer() {}

    public static synchronized void ensureStarted(Context ctx) {
        appContext = ctx.getApplicationContext();
        try { Diag.init(appContext); } catch (Throwable ignored) {}
        if (started) return;
        started = true;
        Thread t = new Thread(CmdServer::serve, "brake-cmd-server");
        t.setDaemon(true);
        t.start();
    }

    private static void serve() {
        while (true) {
            try (ServerSocket server = new ServerSocket(
                    PORT, 8, InetAddress.getByName("127.0.0.1"))) {
                Diag.serverState = "listening 127.0.0.1:" + PORT + " ✓";
                Diag.serverStartedAtMs = System.currentTimeMillis();
                Log.i(TAG, Diag.serverState);
                while (true) {
                    Socket s = server.accept();
                    Thread h = new Thread(() -> handle(s));
                    h.setDaemon(true);
                    h.start();
                }
            } catch (Throwable e) {
                Diag.serverState = "restarting after: " + e;
                Log.e(TAG, "server died, restarting", e);
                try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
            }
        }
    }

    private static void handle(Socket s) {
        try (Socket sock = s) {
            sock.setSoTimeout(3000);
            BufferedReader in = new BufferedReader(new InputStreamReader(
                    sock.getInputStream(), StandardCharsets.UTF_8));
            String line = in.readLine();
            String cmd = parseCmd(line);
            String result = execute(cmd);
            byte[] body = result.getBytes(StandardCharsets.UTF_8);
            OutputStream out = sock.getOutputStream();
            String head = "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\n"
                    + "Content-Length: " + body.length
                    + "\r\nConnection: close\r\n\r\n";
            out.write(head.getBytes(StandardCharsets.UTF_8));
            out.write(body);
            out.flush();
        } catch (Throwable e) {
            Log.e(TAG, "handle failed", e);
        }
    }

    static String parseCmd(String requestLine) {
        if (requestLine == null) return "";
        int i = requestLine.indexOf("c=");
        if (i < 0) return "";
        String rest = requestLine.substring(i + 2);
        int end = rest.length();
        for (int j = 0; j < rest.length(); j++) {
            char ch = rest.charAt(j);
            if (ch == ' ' || ch == '&') { end = j; break; }
        }
        return rest.substring(0, end);
    }

    static String execute(String cmd) {
        Diag.cmdCount++;
        Diag.lastCmd = cmd;
        Diag.lastCmdAt = Diag.now();
        String result;
        switch (cmd) {
            case "hello":
                result = "OK PONG BrainrotBrake";
                break;
            case "brake_status":
                Brake.init(appContext);
                result = Brake.status();
                break;
            case "brake_unlock":
                Brake.init(appContext);
                result = Brake.unlock();
                break;
            default:
                result = "ERR unknown cmd";
        }
        Diag.lastExecResult = result + " " + Diag.now();
        try { Diag.persist(); } catch (Throwable ignored) {}
        return result;
    }
}
