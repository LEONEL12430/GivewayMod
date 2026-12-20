package com.giveaway;

import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Pattern;

/** Read-only anonymous Twitch chat connection (no login / token needed). */
public class TwitchChat {
    private static final Pattern IGN = Pattern.compile("^\\.?[A-Za-z0-9_]{3,16}$");

    private volatile boolean running;
    private volatile boolean connected;
    private Thread thread;
    private Socket socket;
    private BufferedWriter out;
    public volatile String status = "Not connected";

    public boolean isActive() { return running; }
    public boolean isConnected() { return connected; }

    public synchronized void connect(String ch) {
        disconnect();
        final String channel = ch.trim().toLowerCase(Locale.ROOT).replace("#", "");
        if (channel.isEmpty()) { status = "Enter a channel"; return; }
        running = true;
        thread = new Thread(() -> loop(channel), "Giveaway-Twitch");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void disconnect() {
        running = false;
        connected = false;
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        status = "Not connected";
    }

    private void loop(String channel) {
        while (running) {
            try {
                status = "Connecting...";
                socket = SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697);
                socket.setSoTimeout(6 * 60 * 1000);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                send("PASS SCHMOOPIIE");
                send("NICK justinfan" + (10000 + new Random().nextInt(80000)));
                send("JOIN #" + channel);
                connected = true;
                status = "Connected: #" + channel;

                String line;
                while (running && (line = in.readLine()) != null) {
                    if (line.startsWith("PING")) { send("PONG :tmi.twitch.tv"); continue; }
                    handle(line);
                }
            } catch (Exception e) {
                if (running) status = "Error: " + e.getClass().getSimpleName();
            } finally {
                connected = false;
                try { if (socket != null) socket.close(); } catch (IOException ignored) {}
            }
            if (running) {
                status = "Reconnecting...";
                try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
            }
        }
    }

    private synchronized void send(String s) throws IOException {
        out.write(s + "\r\n");
        out.flush();
    }

    private void handle(String line) {
        // :user!user@user.tmi.twitch.tv PRIVMSG #channel :message
        int p = line.indexOf(" PRIVMSG ");
        if (p < 0 || !line.startsWith(":")) return;
        int bang = line.indexOf('!');
        if (bang < 0) return;
        String user = line.substring(1, bang);
        int m = line.indexOf(" :", p);
        if (m < 0) return;
        String msg = line.substring(m + 2).trim();

        String[] parts = msg.split("\\s+");
        if (parts.length >= 2 && parts[0].equalsIgnoreCase("!join")) {
            String ign = parts[1];
            if (IGN.matcher(ign).matches()) GiveawayState.addEntry(user, ign);
        }
    }
}
