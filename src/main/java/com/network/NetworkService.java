package com.network;

import com.domain.Product;
import com.utils.Response;

import java.io.*;
import java.net.*;

public class NetworkService {
    
    private static final int PORT = 5555;
    private ServerSocket serverSocket;
    private Thread serverThread;
    private String remoteIP;
    private NetworkCallback callback;
    
    public interface NetworkCallback {
        void onDataReceived(Product[] products);
        void onConnectionStatusChanged(boolean connected);
    }
    
    /**
     * Set the callback for network events
     */
    public void setCallback(NetworkCallback callback) {
        this.callback = callback;
    }
    
    /**
     * Set the remote IP address of the other computer
     */
    public void setRemoteIP(String ip) {
        this.remoteIP = ip;
    }
    
    /**
     * Start the server to listen for incoming connections
     */
    public void startServer() {
        serverThread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                System.out.println("Server started on port " + PORT);
                if (callback != null) {
                    callback.onConnectionStatusChanged(true);
                }
                
                while (true) {
                    Socket socket = serverSocket.accept();
                    System.out.println("Client connected from " + socket.getInetAddress().getHostAddress());
                    handleClientRequest(socket);
                }
            } catch (SocketException e) {
                System.out.println("Server stopped");
            } catch (IOException e) {
                System.err.println("Server error: " + e.getMessage());
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();
    }
    
    /**
     * Stop the server
     */
    public void stopServer() {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing server: " + e.getMessage());
        }
    }
    
    /**
     * Handle incoming client requests
     */
    private void handleClientRequest(Socket socket) {
        new Thread(() -> {
            try (ObjectInputStream ois = new ObjectInputStream(socket.getInputStream());
                 ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream())) {
                
                String request = (String) ois.readObject();
                System.out.println("Received request: " + request);
                
                if ("DATA_REQUEST".equals(request)) {
                    // Notify through callback that data was requested
                    if (callback != null) {
                        callback.onDataReceived(null); // null indicates a request, not actual data
                    }
                } else if ("DATA_RESPONSE".equals(request)) {
                    // Receive product data from remote peer
                    try {
                        Product[] products = (Product[]) ois.readObject();
                        System.out.println("Received " + products.length + " products from remote");
                        if (callback != null) {
                            callback.onDataReceived(products);
                        }
                    } catch (ClassNotFoundException | EOFException e) {
                        System.err.println("Error deserializing products: " + e.getMessage());
                    }
                }
            } catch (IOException | ClassNotFoundException e) {
                System.err.println("Error handling client: " + e.getMessage());
            } finally {
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("Error closing socket: " + e.getMessage());
                }
            }
        }).start();
    }
    
    /**
     * Check connection to remote computer
     */
    public Response checkConnection() {
        if (remoteIP == null || remoteIP.isEmpty()) {
            return new Response(false, "Por favor ingresa una dirección IP");
        }
        
        try (Socket socket = new Socket(remoteIP, PORT)) {
            socket.close();
            return new Response(true, "Conexión exitosa con " + remoteIP);
        } catch (SocketTimeoutException e) {
            return new Response(false, "La conexión tardó demasiado. Verifica la IP.");
        } catch (ConnectException e) {
            return new Response(false, "No se puede conectar a " + remoteIP + ". Verifica que la IP sea correcta.");
        } catch (UnknownHostException e) {
            return new Response(false, "Host desconocido: " + remoteIP);
        } catch (IOException e) {
            return new Response(false, "Error de conexión: " + e.getMessage());
        }
    }
    
    /**
     * Send a data request to the remote computer
     */
    public Response requestData() {
        if (remoteIP == null || remoteIP.isEmpty()) {
            return new Response(false, "Por favor ingresa una dirección IP");
        }
        
        new Thread(() -> {
            try (Socket socket = new Socket(remoteIP, PORT);
                 ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream())) {
                
                oos.writeObject("DATA_REQUEST");
                oos.flush();
                System.out.println("Data request sent to " + remoteIP);
            } catch (IOException e) {
                System.err.println("Error sending data request: " + e.getMessage());
            }
        }).start();
        
        return new Response(true, "Solicitud de datos enviada a " + remoteIP);
    }
    
    /**
     * Send products to the requesting computer
     */
    public Response sendProducts(Product[] products) {
        if (remoteIP == null || remoteIP.isEmpty()) {
            return new Response(false, "Por favor ingresa una dirección IP");
        }
        
        new Thread(() -> {
            try (Socket socket = new Socket(remoteIP, PORT);
                 ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream())) {
                
                oos.writeObject("DATA_RESPONSE");
                oos.writeObject(products);
                oos.flush();
                System.out.println("Products sent to " + remoteIP);
            } catch (IOException e) {
                System.err.println("Error sending products: " + e.getMessage());
            }
        }).start();
        
        return new Response(true, "Datos enviados a " + remoteIP);
    }
}
