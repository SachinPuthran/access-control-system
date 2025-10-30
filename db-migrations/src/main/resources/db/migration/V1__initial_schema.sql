-- =====================================================
-- POLICY AND ACCESS CONTROL SCHEMA
-- =====================================================

-- Services table
CREATE TABLE services (
                          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                          name VARCHAR(100) UNIQUE NOT NULL,
                          description TEXT,
                          base_url VARCHAR(255),
                          created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Resources table (API endpoints)
CREATE TABLE resources (
                           id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                           service_id UUID NOT NULL REFERENCES services(id) ON DELETE CASCADE,
                           endpoint VARCHAR(255) NOT NULL,
                           method VARCHAR(10),
                           visibility VARCHAR(20) NOT NULL CHECK (visibility IN ('PUBLIC', 'INTERNAL', 'PARTNER')),
                           description TEXT,
                           created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                           UNIQUE(service_id, endpoint, method)
);

-- Roles table
CREATE TABLE roles (
                       id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                       name VARCHAR(100) UNIQUE NOT NULL,
                       description TEXT,
                       created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Permissions table
CREATE TABLE permissions (
                             id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                             role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
                             resource_id UUID NOT NULL REFERENCES resources(id) ON DELETE CASCADE,
                             actions JSONB NOT NULL,
                             conditions JSONB,
                             created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                             UNIQUE(role_id, resource_id)
);

-- User roles table
CREATE TABLE user_roles (
                            user_id UUID NOT NULL,
                            role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
                            organization_id UUID,
                            created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                            PRIMARY KEY (user_id, role_id)
);

-- Access logs table
CREATE TABLE access_logs (
                             id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                             user_id UUID NOT NULL,
                             resource_id UUID REFERENCES resources(id) ON DELETE SET NULL,
                             action VARCHAR(50) NOT NULL,
                             allowed BOOLEAN NOT NULL,
                             reason TEXT,
                             ip_address INET,
                             user_agent TEXT,
                             created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Indexes for policy schema
CREATE INDEX idx_user_roles_user ON user_roles(user_id);
CREATE INDEX idx_user_roles_role ON user_roles(role_id);
CREATE INDEX idx_permissions_role ON permissions(role_id);
CREATE INDEX idx_permissions_resource ON permissions(resource_id);
CREATE INDEX idx_resources_endpoint ON resources(endpoint);
CREATE INDEX idx_access_logs_user_time ON access_logs(user_id, created_at);
CREATE INDEX idx_access_logs_resource ON access_logs(resource_id);

-- =====================================================
-- AUTHENTICATION SCHEMA
-- =====================================================

-- User credentials table
CREATE TABLE user_credentials (
                                  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                  user_id UUID NOT NULL,
                                  email VARCHAR(255) NOT NULL,
                                  auth_method VARCHAR(50) NOT NULL,
                                  credential_data TEXT,
                                  enabled BOOLEAN NOT NULL DEFAULT true,
                                  verified BOOLEAN NOT NULL DEFAULT false,
                                  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Passkey credentials table
CREATE TABLE passkey_credentials (
                                     id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                     user_id UUID NOT NULL,
                                     credential_id VARCHAR(255) UNIQUE NOT NULL,
                                     public_key BYTEA NOT NULL,
                                     counter BIGINT NOT NULL,
                                     device_name VARCHAR(100),
                                     authenticator_type VARCHAR(50) NOT NULL,
                                     enabled BOOLEAN NOT NULL DEFAULT true,
                                     created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                     last_used_at TIMESTAMP
);

-- Magic links table
CREATE TABLE magic_links (
                             id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                             user_id UUID NOT NULL,
                             token VARCHAR(255) UNIQUE NOT NULL,
                             email VARCHAR(255) NOT NULL,
                             used BOOLEAN NOT NULL DEFAULT false,
                             expires_at TIMESTAMP NOT NULL,
                             created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                             used_at TIMESTAMP
);

-- TOTP secrets table
CREATE TABLE totp_secrets (
                              id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                              user_id UUID NOT NULL,
                              secret VARCHAR(255) NOT NULL,
                              device_name VARCHAR(100),
                              enabled BOOLEAN NOT NULL DEFAULT true,
                              created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- OAuth connections table
CREATE TABLE oauth_connections (
                                   id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                   user_id UUID NOT NULL,
                                   provider VARCHAR(50) NOT NULL,
                                   provider_id VARCHAR(255) NOT NULL,
                                   access_token TEXT,
                                   refresh_token TEXT,
                                   expires_at TIMESTAMP,
                                   created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                   updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                   UNIQUE(provider, provider_id)
);

-- Biometric credentials table
CREATE TABLE biometric_credentials (
                                       id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                       user_id UUID NOT NULL,
                                       credential_id VARCHAR(255) UNIQUE NOT NULL,
                                       public_key BYTEA NOT NULL,
                                       counter BIGINT NOT NULL,
                                       authenticator_type VARCHAR(50) NOT NULL,
                                       device_info JSONB,
                                       aaguid VARCHAR(100),
                                       enabled BOOLEAN NOT NULL DEFAULT true,
                                       created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                       last_used_at TIMESTAMP
);

-- YubiKey OTP credentials table
CREATE TABLE yubikey_credentials (
                                     id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                     user_id UUID NOT NULL,
                                     public_id VARCHAR(12) UNIQUE NOT NULL,
                                     nickname VARCHAR(100),
                                     last_counter INTEGER,
                                     last_session INTEGER,
                                     enabled BOOLEAN NOT NULL DEFAULT true,
                                     created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                     last_used_at TIMESTAMP
);

-- YubiKey FIDO2 credentials table
CREATE TABLE yubikey_fido2_credentials (
                                           id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                           user_id UUID NOT NULL,
                                           credential_id VARCHAR(255) UNIQUE NOT NULL,
                                           public_key BYTEA NOT NULL,
                                           counter BIGINT NOT NULL,
                                           nickname VARCHAR(100),
                                           serial_number VARCHAR(50),
                                           firmware_version VARCHAR(20),
                                           enabled BOOLEAN NOT NULL DEFAULT true,
                                           created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                                           last_used_at TIMESTAMP
);

-- Indexes for authentication schema
CREATE INDEX idx_user_credentials_email ON user_credentials(email);
CREATE INDEX idx_user_credentials_user_id ON user_credentials(user_id);
CREATE INDEX idx_passkey_credentials_user ON passkey_credentials(user_id);
CREATE INDEX idx_magic_links_token ON magic_links(token);
CREATE INDEX idx_magic_links_user ON magic_links(user_id);
CREATE INDEX idx_oauth_connections_user ON oauth_connections(user_id);
CREATE INDEX idx_oauth_connections_provider ON oauth_connections(provider, provider_id);
CREATE INDEX idx_biometric_credentials_user ON biometric_credentials(user_id);
CREATE INDEX idx_yubikey_credentials_user ON yubikey_credentials(user_id);
CREATE INDEX idx_yubikey_fido2_credentials_user ON yubikey_fido2_credentials(user_id);

-- =====================================================
-- BUSINESS DOMAIN SCHEMA (Example: Products)
-- =====================================================

-- Products table
CREATE TABLE products (
                          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                          name VARCHAR(255) NOT NULL,
                          description TEXT,
                          price DECIMAL(10, 2) NOT NULL,
                          stock_quantity INTEGER NOT NULL DEFAULT 0,
                          category VARCHAR(100),
                          sku VARCHAR(100) UNIQUE,
                          active BOOLEAN NOT NULL DEFAULT true,
                          created_by UUID NOT NULL,
                          organization_id UUID,
                          created_at TIMESTAMP NOT NULL DEFAULT NOW(),
                          updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Product images table
CREATE TABLE product_images (
                                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
                                image_url VARCHAR(500) NOT NULL,
                                is_primary BOOLEAN NOT NULL DEFAULT false,
                                display_order INTEGER NOT NULL DEFAULT 0,
                                created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Categories table
CREATE TABLE categories (
                            id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                            name VARCHAR(100) UNIQUE NOT NULL,
                            description TEXT,
                            parent_category_id UUID REFERENCES categories(id),
                            created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Indexes for business schema
CREATE INDEX idx_products_category ON products(category);
CREATE INDEX idx_products_organization ON products(organization_id);
CREATE INDEX idx_products_created_by ON products(created_by);
CREATE INDEX idx_products_sku ON products(sku);
CREATE INDEX idx_product_images_product ON product_images(product_id);