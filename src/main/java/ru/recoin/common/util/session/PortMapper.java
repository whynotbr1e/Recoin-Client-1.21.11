package ru.recoin.common.util.session;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PortMapper {
    private static final String SSDP_HOST = "239.255.255.250";
    private static final int SSDP_PORT = 1900;
    private static final String[] SEARCH_TARGETS = {
            "urn:schemas-upnp-org:device:InternetGatewayDevice:1",
            "urn:schemas-upnp-org:service:WANIPConnection:1",
            "urn:schemas-upnp-org:service:WANPPPConnection:1",
            "upnp:rootdevice"
    };
    private static final Pattern LOCATION = Pattern.compile("(?im)^location:\\s*(\\S+)");
    private static final Pattern SERVICE = Pattern.compile("(?is)<service>(.*?)</service>");
    private static final String DESCRIPTION = "Recoin Session";
    private static volatile Mapping active;
    private static volatile String state = "проброс порта не запускался";
    private static volatile int generation;

    private PortMapper() {
    }

    public static String state() {
        return state;
    }

    public static void open(int port, Consumer<String> report) {
        int current = ++generation;
        state = "ищу роутер для проброса порта...";
        Thread thread = new Thread(() -> {
            String result = map(port);
            if (current != generation) {
                close();
                return;
            }
            state = result;
            report.accept(result);
        }, "recoin-session-upnp");
        thread.setDaemon(true);
        thread.start();
    }

    public static void close() {
        generation++;
        Mapping mapping = active;
        active = null;
        state = "проброс порта не запускался";
        if (mapping == null) return;
        Thread thread = new Thread(() -> {
            try {
                soap(mapping.controlUrl, mapping.serviceType, "DeletePortMapping",
                        "<NewRemoteHost></NewRemoteHost><NewExternalPort>" + mapping.port
                                + "</NewExternalPort><NewProtocol>TCP</NewProtocol>");
            } catch (IOException ignored) {
            }
        }, "recoin-session-upnp-close");
        thread.setDaemon(true);
        thread.start();
    }

    private static String map(int port) {
        List<String> locations = discover();
        if (locations.isEmpty()) {
            return "Роутер с UPnP не найден. Включи UPnP в настройках роутера или пробрось TCP-порт " + port + " вручную";
        }
        String lastError = "роутер отклонил проброс";
        for (String location : locations) {
            try {
                Gateway gateway = describe(location);
                if (gateway == null) continue;
                String internal = localAddressFor(gateway.controlUrl);
                if (internal == null) continue;
                String error = addMapping(gateway, port, internal, 0);
                if (error != null) error = addMapping(gateway, port, internal, 3600);
                if (error != null) {
                    lastError = error;
                    continue;
                }
                active = new Mapping(gateway.controlUrl, gateway.serviceType, port);
                String external = externalAddress(gateway);
                if (external == null) {
                    return "Порт " + port + " проброшен на роутере, но роутер не сообщил внешний IP";
                }
                if (isPrivate(external)) {
                    return "Порт " + port + " проброшен, но у роутера серый IP " + external
                            + " — провайдер не даёт заходить к тебе снаружи. Нужен белый IP у провайдера или VPN (Radmin)";
                }
                return "Порт проброшен. Адрес для друга: " + external + ":" + port;
            } catch (IOException error) {
                lastError = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            }
        }
        return "Не удалось пробросить порт через UPnP (" + lastError + "). Пробрось TCP-порт " + port + " на роутере вручную";
    }

    private static List<String> discover() {
        Set<String> locations = new LinkedHashSet<>();
        for (InetAddress local : localAddresses()) {
            try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress(local, 0))) {
                socket.setSoTimeout(1500);
                InetAddress group = InetAddress.getByName(SSDP_HOST);
                for (String target : SEARCH_TARGETS) {
                    byte[] request = ("M-SEARCH * HTTP/1.1\r\nHOST: " + SSDP_HOST + ":" + SSDP_PORT
                            + "\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: " + target + "\r\n\r\n")
                            .getBytes(StandardCharsets.US_ASCII);
                    socket.send(new DatagramPacket(request, request.length, group, SSDP_PORT));
                }
                byte[] buffer = new byte[2048];
                long deadline = System.currentTimeMillis() + 2500L;
                while (System.currentTimeMillis() < deadline) {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    try {
                        socket.receive(packet);
                    } catch (SocketTimeoutException timeout) {
                        break;
                    }
                    Matcher matcher = LOCATION.matcher(new String(packet.getData(), 0, packet.getLength(), StandardCharsets.US_ASCII));
                    if (matcher.find()) locations.add(matcher.group(1).trim());
                }
            } catch (IOException ignored) {
            }
        }
        return new ArrayList<>(locations);
    }

    private static List<InetAddress> localAddresses() {
        List<InetAddress> result = new ArrayList<>();
        try {
            for (NetworkInterface iface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual() || !iface.supportsMulticast()) continue;
                for (InetAddress address : Collections.list(iface.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) result.add(address);
                }
            }
        } catch (IOException ignored) {
        }
        return result;
    }

    private static Gateway describe(String location) throws IOException {
        String xml = fetch(location);
        String base = tag(xml, "URLBase");
        Matcher services = SERVICE.matcher(xml);
        while (services.find()) {
            String service = services.group(1);
            String type = tag(service, "serviceType");
            if (type == null) continue;
            if (!type.contains("WANIPConnection") && !type.contains("WANPPPConnection")) continue;
            String control = tag(service, "controlURL");
            if (control == null) continue;
            String resolved = URI.create(base != null && !base.isBlank() ? base : location).resolve(control.trim()).toString();
            return new Gateway(resolved, type.trim());
        }
        return null;
    }

    private static String addMapping(Gateway gateway, int port, String internal, int lease) {
        try {
            soap(gateway.controlUrl, gateway.serviceType, "AddPortMapping",
                    "<NewRemoteHost></NewRemoteHost><NewExternalPort>" + port + "</NewExternalPort>"
                            + "<NewProtocol>TCP</NewProtocol><NewInternalPort>" + port + "</NewInternalPort>"
                            + "<NewInternalClient>" + internal + "</NewInternalClient><NewEnabled>1</NewEnabled>"
                            + "<NewPortMappingDescription>" + DESCRIPTION + "</NewPortMappingDescription>"
                            + "<NewLeaseDuration>" + lease + "</NewLeaseDuration>");
            return null;
        } catch (IOException error) {
            return error.getMessage() == null ? "ошибка роутера" : error.getMessage();
        }
    }

    private static String externalAddress(Gateway gateway) {
        try {
            String response = soap(gateway.controlUrl, gateway.serviceType, "GetExternalIPAddress", "");
            String address = tag(response, "NewExternalIPAddress");
            return address == null || address.isBlank() ? null : address.trim();
        } catch (IOException error) {
            return null;
        }
    }

    private static String localAddressFor(String url) {
        try {
            URL target = URI.create(url).toURL();
            int port = target.getPort() == -1 ? target.getDefaultPort() : target.getPort();
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(target.getHost(), port), 2000);
                return socket.getLocalAddress().getHostAddress();
            }
        } catch (IOException | IllegalArgumentException error) {
            return null;
        }
    }

    private static String soap(String controlUrl, String serviceType, String action, String arguments) throws IOException {
        String body = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\""
                + " s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:" + action
                + " xmlns:u=\"" + serviceType + "\">" + arguments + "</u:" + action + "></s:Body></s:Envelope>";
        HttpURLConnection connection = (HttpURLConnection) URI.create(controlUrl).toURL().openConnection();
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(5000);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        connection.setRequestProperty("SOAPAction", "\"" + serviceType + "#" + action + "\"");
        try (OutputStream out = connection.getOutputStream()) {
            out.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        String response = stream == null ? "" : read(stream);
        if (code >= 400) {
            String description = tag(response, "errorDescription");
            String errorCode = tag(response, "errorCode");
            throw new IOException(description != null ? description + (errorCode != null ? " (" + errorCode + ")" : "") : "HTTP " + code);
        }
        return response;
    }

    private static String fetch(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(5000);
        try (InputStream stream = connection.getInputStream()) {
            return read(stream);
        }
    }

    private static String read(InputStream stream) throws IOException {
        try (stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            stream.transferTo(out);
            return out.toString(StandardCharsets.UTF_8);
        }
    }

    private static String tag(String xml, String name) {
        if (xml == null) return null;
        Matcher matcher = Pattern.compile("(?is)<(?:\\w+:)?" + name + "(?:\\s[^>]*)?>(.*?)</(?:\\w+:)?" + name + ">").matcher(xml);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private static boolean isPrivate(String address) {
        try {
            InetAddress parsed = InetAddress.getByName(address);
            if (parsed.isSiteLocalAddress() || parsed.isLoopbackAddress() || parsed.isLinkLocalAddress() || parsed.isAnyLocalAddress()) {
                return true;
            }
            byte[] bytes = parsed.getAddress();
            return bytes.length == 4 && (bytes[0] & 0xFF) == 100 && (bytes[1] & 0xC0) == 64;
        } catch (IOException error) {
            return false;
        }
    }

    private record Gateway(String controlUrl, String serviceType) {
    }

    private record Mapping(String controlUrl, String serviceType, int port) {
    }
}
