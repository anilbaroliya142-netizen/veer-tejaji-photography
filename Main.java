
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.net.InetSocketAddress;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;

public class Main {

    private static String getContentType(String fileName) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        if (lower.endsWith(".gif")) {
            return "image/gif";
        }
        return "application/octet-stream";
    }

    private static void sendText(HttpExchange exchange, int status, String body) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(status, data.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(data);
        }
    }

    public static void main(String[] args) throws IOException {

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8081"));
        HttpServer server = HttpServer.create(
            new InetSocketAddress(port), 0
        );

        Path imagesRoot = Paths.get("images").toAbsolutePath().normalize();

        // IMAGES
        server.createContext("/images/", exchange -> {
            String requestPath = exchange.getRequestURI().getPath();
            String relative = requestPath.substring("/images/".length());
            Path target = imagesRoot.resolve(relative).normalize();

            if (!target.startsWith(imagesRoot) || !Files.isRegularFile(target)) {
                sendText(exchange, 404, "Image not found");
                return;
            }

            byte[] data = Files.readAllBytes(target);
            exchange.getResponseHeaders().set(
                "Content-Type",
                getContentType(target.getFileName().toString())
            );
            exchange.getResponseHeaders().set("Cache-Control", "public, max-age=3600");
            exchange.sendResponseHeaders(200, data.length);

            try (OutputStream os = exchange.getResponseBody()) {
                os.write(data);
            }
        });

        // HOME PAGE & SEO FILES
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            Path targetFile;
            String contentType;

            if (path.equals("/") || path.equals("/index.html")) {
                targetFile = Paths.get("index.html");
                contentType = "text/html; charset=UTF-8";
            } else if (path.equals("/robots.txt")) {
                targetFile = Paths.get("robots.txt");
                contentType = "text/plain; charset=UTF-8";
            } else if (path.equals("/sitemap.xml")) {
                targetFile = Paths.get("sitemap.xml");
                contentType = "application/xml; charset=UTF-8";
            } else {
                sendText(exchange, 404, "Not found");
                return;
            }

            if (!Files.isRegularFile(targetFile)) {
                sendText(exchange, 404, "Not found");
                return;
            }

            byte[] data = Files.readAllBytes(targetFile);

            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, data.length);

            try (OutputStream os = exchange.getResponseBody()) {
                os.write(data);
            }
        });

        // BOOKING SYSTEM
        server.createContext("/booking", exchange -> {

            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                String response = "Only POST requests are allowed";
                byte[] data = response.getBytes(StandardCharsets.UTF_8);

                exchange.sendResponseHeaders(405, data.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(data);
                }
                return;
            }

            try {
                String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
                );

                Map<String, String> booking = new HashMap<>();

                for (String pair : body.split("&")) {

                    String[] parts = pair.split("=", 2);

                    String key = URLDecoder.decode(
                        parts[0], StandardCharsets.UTF_8
                    );

                    String value = parts.length > 1
                        ? URLDecoder.decode(
                            parts[1], StandardCharsets.UTF_8
                        )
                        : "";

                    booking.put(key, value);
                }

                String eventDate = booking.getOrDefault("Event Date", booking.getOrDefault("Event+Date", ""));
                String photoType = booking.getOrDefault("Photography Type", booking.getOrDefault("Photography+Type", ""));

                String record =
                    "Name: " + booking.getOrDefault("Name", "") + "\n" +
                    "Phone: " + booking.getOrDefault("Phone", "") + "\n" +
                    "Event Date: " + eventDate + "\n" +
                    "Photography Type: " + photoType + "\n" +
                    "Message: " + booking.getOrDefault("Message", "") + "\n" +
                    "------------------------------\n";

                Files.writeString(
                    Paths.get("bookings.txt"),
                    record,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
                );

                String response = "Booking saved successfully!";

                exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/plain; charset=UTF-8"
                );

                byte[] data = response.getBytes(StandardCharsets.UTF_8);

                exchange.sendResponseHeaders(200, data.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(data);
                }

                System.out.println("New booking received!");

            } catch (Exception e) {

                String response = "Booking could not be saved.";

                byte[] data = response.getBytes(StandardCharsets.UTF_8);

                exchange.sendResponseHeaders(500, data.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(data);
                }

                e.printStackTrace();
            }
        });

        server.start();

        System.out.println(
            "Server started at http://localhost:8081/"
        );
    }
}
