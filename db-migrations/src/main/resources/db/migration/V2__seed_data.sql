-- =====================================================
-- SEED DATA FOR POLICY SERVICE
-- =====================================================

-- Insert sample services
INSERT INTO services (name, description) VALUES
                                             ('user-service', 'User management service'),
                                             ('product-service', 'Product catalog service'),
                                             ('order-service', 'Order processing service');

-- Insert sample roles
INSERT INTO roles (name, description) VALUES
                                          ('admin', 'Administrator with full access'),
                                          ('user', 'Regular user with limited access'),
                                          ('guest', 'Guest user with read-only access'),
                                          ('product_manager', 'Product management access'),
                                          ('viewer', 'Read-only access to all resources');

-- Get service and role IDs
DO $$
DECLARE
user_service_id UUID;
    product_service_id UUID;
    admin_role_id UUID;
    user_role_id UUID;
    guest_role_id UUID;
    product_manager_role_id UUID;
    viewer_role_id UUID;

    users_list_resource_id UUID;
    users_get_resource_id UUID;
    users_create_resource_id UUID;
    users_update_resource_id UUID;
    users_delete_resource_id UUID;

    products_list_resource_id UUID;
    products_get_resource_id UUID;
    products_create_resource_id UUID;
    products_update_resource_id UUID;
    products_delete_resource_id UUID;
BEGIN
    -- Get service IDs
SELECT id INTO user_service_id FROM services WHERE name = 'user-service';
SELECT id INTO product_service_id FROM services WHERE name = 'product-service';

-- Get role IDs
SELECT id INTO admin_role_id FROM roles WHERE name = 'admin';
SELECT id INTO user_role_id FROM roles WHERE name = 'user';
SELECT id INTO guest_role_id FROM roles WHERE name = 'guest';
SELECT id INTO product_manager_role_id FROM roles WHERE name = 'product_manager';
SELECT id INTO viewer_role_id FROM roles WHERE name = 'viewer';

-- =====================================================
-- USER SERVICE RESOURCES
-- =====================================================

-- User service endpoints
INSERT INTO resources (service_id, endpoint, method, visibility, description) VALUES
                                                                                  (user_service_id, 'user-service:/api/users', 'GET', 'INTERNAL', 'List all users'),
                                                                                  (user_service_id, 'user-service:/api/users/{id}', 'GET', 'INTERNAL', 'Get user by ID'),
                                                                                  (user_service_id, 'user-service:/api/users', 'POST', 'INTERNAL', 'Create user'),
                                                                                  (user_service_id, 'user-service:/api/users/{id}', 'PUT', 'INTERNAL', 'Update user'),
                                                                                  (user_service_id, 'user-service:/api/users/{id}', 'DELETE', 'INTERNAL', 'Delete user'),
                                                                                  (user_service_id, 'user-service:/api/public/profile', 'GET', 'PUBLIC', 'Public profile endpoint');

-- Get user service resource IDs
SELECT id INTO users_list_resource_id FROM resources WHERE endpoint = 'user-service:/api/users' AND method = 'GET';
SELECT id INTO users_get_resource_id FROM resources WHERE endpoint = 'user-service:/api/users/{id}' AND method = 'GET';
SELECT id INTO users_create_resource_id FROM resources WHERE endpoint = 'user-service:/api/users' AND method = 'POST';
SELECT id INTO users_update_resource_id FROM resources WHERE endpoint = 'user-service:/api/users/{id}' AND method = 'PUT';
SELECT id INTO users_delete_resource_id FROM resources WHERE endpoint = 'user-service:/api/users/{id}' AND method = 'DELETE';

-- User service permissions
INSERT INTO permissions (role_id, resource_id, actions) VALUES
                                                            -- Admin has full access
                                                            (admin_role_id, users_list_resource_id, '["read"]'::jsonb),
                                                            (admin_role_id, users_get_resource_id, '["read"]'::jsonb),
                                                            (admin_role_id, users_create_resource_id, '["create"]'::jsonb),
                                                            (admin_role_id, users_update_resource_id, '["update"]'::jsonb),
                                                            (admin_role_id, users_delete_resource_id, '["delete"]'::jsonb),

                                                            -- Regular user can read
                                                            (user_role_id, users_get_resource_id, '["read"]'::jsonb),

                                                            -- Guest can read
                                                            (guest_role_id, users_get_resource_id, '["read"]'::jsonb);

-- =====================================================
-- PRODUCT SERVICE RESOURCES (GraphQL)
-- =====================================================

-- Product service endpoints (GraphQL queries and mutations)
INSERT INTO resources (service_id, endpoint, method, visibility, description) VALUES
                                                                                  (product_service_id, 'product-service:/graphql/products', 'GET', 'PUBLIC', 'Query products (GraphQL)'),
                                                                                  (product_service_id, 'product-service:/graphql/product', 'GET', 'PUBLIC', 'Get single product (GraphQL)'),
                                                                                  (product_service_id, 'product-service:/graphql/createProduct', 'POST', 'INTERNAL', 'Create product (GraphQL)'),
                                                                                  (product_service_id, 'product-service:/graphql/updateProduct', 'PUT', 'INTERNAL', 'Update product (GraphQL)'),
                                                                                  (product_service_id, 'product-service:/graphql/deleteProduct', 'DELETE', 'INTERNAL', 'Delete product (GraphQL)'),
                                                                                  (product_service_id, 'product-service:/graphql/categories', 'GET', 'PUBLIC', 'Query categories (GraphQL)'),
                                                                                  (product_service_id, 'product-service:/api/products/export', 'GET', 'INTERNAL', 'Export products (REST)');

-- Get product service resource IDs
SELECT id INTO products_list_resource_id FROM resources WHERE endpoint = 'product-service:/graphql/products';
SELECT id INTO products_get_resource_id FROM resources WHERE endpoint = 'product-service:/graphql/product';
SELECT id INTO products_create_resource_id FROM resources WHERE endpoint = 'product-service:/graphql/createProduct';
SELECT id INTO products_update_resource_id FROM resources WHERE endpoint = 'product-service:/graphql/updateProduct';
SELECT id INTO products_delete_resource_id FROM resources WHERE endpoint = 'product-service:/graphql/deleteProduct';

-- Product service permissions
INSERT INTO permissions (role_id, resource_id, actions) VALUES
                                                            -- Admin has full access
                                                            (admin_role_id, products_list_resource_id, '["read"]'::jsonb),
                                                            (admin_role_id, products_get_resource_id, '["read"]'::jsonb),
                                                            (admin_role_id, products_create_resource_id, '["create"]'::jsonb),
                                                            (admin_role_id, products_update_resource_id, '["update"]'::jsonb),
                                                            (admin_role_id, products_delete_resource_id, '["delete"]'::jsonb),

                                                            -- Product manager can manage products
                                                            (product_manager_role_id, products_list_resource_id, '["read"]'::jsonb),
                                                            (product_manager_role_id, products_get_resource_id, '["read"]'::jsonb),
                                                            (product_manager_role_id, products_create_resource_id, '["create"]'::jsonb),
                                                            (product_manager_role_id, products_update_resource_id, '["update"]'::jsonb),

                                                            -- Viewer can only read
                                                            (viewer_role_id, products_list_resource_id, '["read"]'::jsonb),
                                                            (viewer_role_id, products_get_resource_id, '["read"]'::jsonb);

END $$;

-- =====================================================
-- SEED DATA FOR PRODUCTS (Example Business Data)
-- =====================================================

-- Insert sample categories
INSERT INTO categories (name, description) VALUES
                                               ('Electronics', 'Electronic devices and gadgets'),
                                               ('Books', 'Physical and digital books'),
                                               ('Clothing', 'Apparel and accessories'),
                                               ('Home & Garden', 'Home improvement and garden supplies');

-- Insert sample products
INSERT INTO products (name, description, price, stock_quantity, category, sku, created_by) VALUES
                                                                                               ('Wireless Mouse', 'Ergonomic wireless mouse with USB receiver', 29.99, 100, 'Electronics', 'ELEC-MOUSE-001', '00000000-0000-0000-0000-000000000001'),
                                                                                               ('Mechanical Keyboard', 'RGB mechanical gaming keyboard', 89.99, 50, 'Electronics', 'ELEC-KB-001', '00000000-0000-0000-0000-000000000001'),
                                                                                               ('USB-C Cable', '2-meter USB-C charging cable', 12.99, 200, 'Electronics', 'ELEC-CABLE-001', '00000000-0000-0000-0000-000000000001'),
                                                                                               ('Clean Code Book', 'A Handbook of Agile Software Craftsmanship', 42.99, 30, 'Books', 'BOOK-TECH-001', '00000000-0000-0000-0000-000000000001'),
                                                                                               ('Cotton T-Shirt', 'Comfortable cotton t-shirt', 19.99, 150, 'Clothing', 'CLOTH-SHIRT-001', '00000000-0000-0000-0000-000000000001');