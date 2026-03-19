package com.main;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import com.logic.ProductService;
import com.utils.Response;
import com.domain.Product;
import com.network.NetworkService;

public class ProductPaneController implements NetworkService.NetworkCallback {
    
    @FXML
    private TextField nameField;
    @FXML
    private TextField priceField;
    @FXML
    private Button createButton;
    @FXML
    private Button deleteFileButton;
    @FXML
    private TableView<Product> productTable;
    @FXML
    private TableColumn<Product, Integer> idColumn;
    @FXML
    private TableColumn<Product, String> nameColumn;
    @FXML
    private TableColumn<Product, Float> priceColumn;
    @FXML
    private Button refreshButton;
    @FXML
    private TextField remoteIPField;
    @FXML
    private Button checkConnectionButton;
    @FXML
    private Button requestDataButton;
    @FXML
    private Label connectionStatusLabel;
    
    private ProductService productService;
    private NetworkService networkService;
    
    @FXML
    public void initialize() {
        this.productService = new ProductService();
        this.networkService = new NetworkService();
        networkService.setCallback(this);
        networkService.startServer();
        
        createButton.setOnAction(event -> handleCreateProduct());
        refreshButton.setOnAction(event -> loadProductsToTable());
        deleteFileButton.setOnAction(event -> handleDeleteDataFile());
        checkConnectionButton.setOnAction(event -> handleCheckConnection());
        requestDataButton.setOnAction(event -> handleRequestData());
        
        setupPriceFieldFilter();
        setupTableColumns();
        loadProductsToTable();
    }
    
    /**
     * Configure table columns to map to Product properties
     */
    private void setupTableColumns() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        priceColumn.setCellValueFactory(new PropertyValueFactory<>("price"));
    }
    
    /**
     * Load all products from the service (array in memory) and populate the table
     */
    private void loadProductsToTable() {
        Product[] products = productService.getAllProducts();
        ObservableList<Product> observableProducts = FXCollections.observableArrayList(products);
        productTable.setItems(observableProducts);
    }
    
    /**
     * Restricts priceField to accept only numbers and one decimal point
     */
    private void setupPriceFieldFilter() {
        TextFormatter<String> formatter = new TextFormatter<>(change -> {
            String newText = change.getControlNewText();
            
            if (newText.isEmpty()) {
                return change;
            }
            
            if (newText.matches("\\d*\\.?\\d*")) {
                if (newText.contains(".")) {
                    long decimalCount = newText.chars().filter(ch -> ch == '.').count();
                    if (decimalCount <= 1) {
                        return change;
                    }
                } else {
                    return change;
                }
            }            
            return null;
        });
        
        priceField.setTextFormatter(formatter);
    }
    
    private void handleCreateProduct() {
        String name = nameField.getText();
        String price = priceField.getText();
        
        // Validate
        if (name.isEmpty() || price.isEmpty()) {
            showError("Porfavor completa todos los campos.");
            return;
        }
        
        // Call service layer
        Response res=productService.saveProduct(name, price);

        if (!res.isSuccess()) {
            showError("Error al guardar el producto: \n" + res.getMessage());
            return;
        }
        else {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Exito");
            alert.setContentText(res.getMessage());
            alert.showAndWait();
        }
        
        // Clear form and refresh table
        clearForm();
        loadProductsToTable();
    }

    private void handleDeleteDataFile() {
        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Confirmar eliminación");
        confirmAlert.setContentText("¿Estás seguro de que deseas eliminar el archivo de datos?");
        if (confirmAlert.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return; // User cancelled
        }
        Response res = productService.deleteDataFile();
        if (!res.isSuccess()) {
            showError("Error al eliminar el archivo de datos: \n" + res.getMessage());
            return;
        }
        else {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Exito");
            alert.setContentText(res.getMessage());
            alert.showAndWait();
        }
        
        // Refresh table to show empty state
        loadProductsToTable();
    }
    
    private void clearForm() {
        nameField.clear();
        priceField.clear();
    }
    
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    /**
     * Handle Check Connection button - test TCP connection to remote IP
     */
    private void handleCheckConnection() {
        String remoteIP = remoteIPField.getText().trim();
        
        if (remoteIP.isEmpty()) {
            showError("Por favor ingresa una dirección IP.");
            return;
        }
        
        networkService.setRemoteIP(remoteIP);
        Response response = networkService.checkConnection();
        
        if (response.isSuccess()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Conexión exitosa");
            alert.setContentText("Conectado a: " + remoteIP);
            alert.showAndWait();
        } else {
            showError("Fallo de conexión: " + response.getMessage());
        }
    }
    
    /**
     * Handle Request Data button - send data request to remote peer
     */
    private void handleRequestData() {
        String remoteIP = remoteIPField.getText().trim();
        
        if (remoteIP.isEmpty()) {
            showError("Por favor ingresa una dirección IP.");
            return;
        }
        
        networkService.setRemoteIP(remoteIP);
        networkService.requestData();
    }
    
    /**
     * Callback fired when data is received from network peer.
     * If products == null, it means a remote peer is requesting our data.
     * If products != null, it means we received actual product data to import.
     */
    @Override
    public void onDataReceived(Product[] products) {
        if (products == null) {
            // Remote peer is requesting our data
            javafx.application.Platform.runLater(() -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                confirm.setTitle("Solicitud de datos");
                confirm.setContentText("Un dispositivo remoto solicita tus datos. ¿Deseas enviarlos?");
                confirm.setHeaderText("Solicitud de datos remota");
                if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                    networkService.sendProducts(productService.getAllProducts());
                    Alert success = new Alert(Alert.AlertType.INFORMATION);
                    success.setTitle("Éxito");
                    success.setContentText("Datos enviados al dispositivo remoto.");
                    success.showAndWait();
                }
            });
        } else {
            // We received product data from remote peer
            javafx.application.Platform.runLater(() -> {
                // Save received products to local file
                productService.replaceAllProducts(products);
                
                // Refresh table to show new products
                loadProductsToTable();
                
                // Notify user
                Alert success = new Alert(Alert.AlertType.INFORMATION);
                success.setTitle("Datos recibidos");
                success.setContentText("Se recibieron " + products.length + " productos del dispositivo remoto.");
                success.showAndWait();
            });
        }
    }
    
    /**
     * Callback fired when connection status changes
     */
    @Override
    public void onConnectionStatusChanged(boolean connected) {
        javafx.application.Platform.runLater(() -> {
            if (connected) {
                connectionStatusLabel.setText("Estado: Conectado");
                connectionStatusLabel.setStyle("-fx-text-fill: #28a745;");
            } else {
                connectionStatusLabel.setText("Estado: Desconectado");
                connectionStatusLabel.setStyle("-fx-text-fill: #dc3545;");
            }
        });
    }
}
