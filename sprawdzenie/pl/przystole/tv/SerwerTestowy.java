package pl.przystole.tv;

import java.io.*;
/** Starts the same LAN server and assets as Android, on a desktop JVM for integration tests. */
public final class SerwerTestowy {
    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        LocalTableServer server = new LocalTableServer(new File(args[1]), n -> new FileInputStream(new File(dir,n)), () -> args[2], Integer.parseInt(args[3]));
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        server.start(); System.out.println(server.localHostUrl()); System.out.flush();
        Thread.currentThread().join();
    }
}
