package com.riderfoods;

import com.riderfoods.api.ApiRouter;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public final class RiderFoodsServer {
    private RiderFoodsServer() {}

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api", new ApiRouter());
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Rider Foods partner API listening at http://localhost:" + port);
    }
}
