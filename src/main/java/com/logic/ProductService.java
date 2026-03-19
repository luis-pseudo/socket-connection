package com.logic;

import com.domain.Product;
import com.utils.Response;

import java.io.*;

public class ProductService {
    
    private static final String DATA_FILE = "src/main/resources/data/products.dat";
    private static final int MAX_PRODUCTS = 10;
    
    private Product[] products;
    private int productCount;
    
    /**
     * Constructor: initializes array and loads products from binary file
     */
    public ProductService() {
        this.products = new Product[MAX_PRODUCTS];
        this.productCount = 0;
        loadProductsFromFile();
    }
    
    /**
     * Load products from binary file using deserialization
     */
    private void loadProductsFromFile() {
        File file = new File(DATA_FILE);
        
        if (!file.exists()) {
            System.out.println("Data file not found. Will create on first save.");
            return;
        }
        
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Product[] loadedProducts = (Product[]) ois.readObject();
            int count = (int) ois.readObject();
            
            // Copy loaded products to our array
            System.arraycopy(loadedProducts, 0, products, 0, Math.min(count, MAX_PRODUCTS));
            productCount = Math.min(count, MAX_PRODUCTS);
            
            System.out.println("Loaded " + productCount + " products from binary file");
        } catch (FileNotFoundException e) {
            System.out.println("Data file not found yet.");
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Error reading file: " + e.getMessage());
        }
    }
    
    /**
     * Save all products to binary file using serialization
     */
    private void saveProductsToFile() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) {
            oos.writeObject(products);
            oos.writeObject(productCount);
            oos.flush();
            System.out.println("Products saved to binary file");
        } catch (IOException e) {
            System.err.println("Error writing to file: " + e.getMessage());
        }
    }
    
    /**
     * Add a new product to the array
     */
    public Response saveProduct(String name, String priceStr) {
        try {
            // Check if array is full
            if (productCount >= MAX_PRODUCTS) {
                return new Response(false, "No se pueden agregar más de " + MAX_PRODUCTS + " productos");
            }
            
            // Validate input
            double price = Double.parseDouble(priceStr);
            if (name.isEmpty()) {
                return new Response(false, "El nombre del producto no puede estar vacío");
            }
            
            // Generate next ID
            int nextId = getNextProductId();
            
            // Create and add product
            Product product = new Product(nextId, name, (float) price);
            products[productCount] = product;
            productCount++;
            
            // Save to file
            saveProductsToFile();
            
            System.out.println("Product saved: ID=" + nextId + ", Name=" + product.getName());
            return new Response(true, "Producto guardado exitosamente con ID: " + nextId);
        } catch (NumberFormatException e) {
            return new Response(false, "Precio inválido: " + priceStr);
        } catch (Exception e) {
            return new Response(false, e.getMessage());
        }
    }
    
    /**
     * Search for a product by ID
     */
    public Response searchProductByID(int id) {
        for (int i = 0; i < productCount; i++) {
            if (products[i].getId() == id) {
                return new Response(true, products[i].toString());
            }
        }
        return new Response(false, "No se encontró el producto con ID: " + id);
    }
    
    /**
     * Delete the data file and clear the array
     */
    public Response deleteDataFile() {
        try {
            File file = new File(DATA_FILE);
            if (file.exists()) {
                if (file.delete()) {
                    // Clear the array
                    products = new Product[MAX_PRODUCTS];
                    productCount = 0;
                    System.out.println("Data file deleted successfully");
                    return new Response(true, "Archivo de datos eliminado correctamente");
                } else {
                    return new Response(false, "No se pudo eliminar el archivo");
                }
            } else {
                return new Response(false, "El archivo no existe");
            }
        } catch (Exception e) {
            return new Response(false, e.getMessage());
        }
    }
    
    /**
     * Get all products as an array
     */
    public Product[] getAllProducts() {
        Product[] result = new Product[productCount];
        System.arraycopy(products, 0, result, 0, productCount);
        return result;
    }
    
    /**
     * Get product count
     */
    public int getProductCount() {
        return productCount;
    }
    
    /**
     * Get next available product ID
     */
    private int getNextProductId() {
        int maxId = 0;
        for (int i = 0; i < productCount; i++) {
            maxId = Math.max(maxId, products[i].getId());
        }
        return maxId + 1;
    }
    
    /**
     * Replace all products with new data (for network imports)
     */
    public Response replaceAllProducts(Product[] newProducts) {
        try {
            // Validate array size
            if (newProducts.length > MAX_PRODUCTS) {
                return new Response(false, "Los datos recibidos contienen demasiados productos (" + newProducts.length + " > " + MAX_PRODUCTS + ")");
            }
            
            // Clear and replace
            products = new Product[MAX_PRODUCTS];
            System.arraycopy(newProducts, 0, products, 0, newProducts.length);
            productCount = newProducts.length;
            
            // Save to file
            saveProductsToFile();
            
            System.out.println("Products replaced with " + productCount + " items from remote");
            return new Response(true, "Productos importados correctamente: " + productCount + " elementos");
        } catch (Exception e) {
            return new Response(false, "Error al importar productos: " + e.getMessage());
        }
    }
}