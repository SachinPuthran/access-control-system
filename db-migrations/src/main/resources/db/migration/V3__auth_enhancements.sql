-- OAuth connections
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

-- Biometric credentials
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

-- YubiKey OTP credentials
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

-- YubiKey FIDO2 credentials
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

-- Indexes
CREATE INDEX idx_oauth_connections_user ON oauth_connections(user_id);
CREATE INDEX idx_oauth_connections_provider ON oauth_connections(provider, provider_id);
CREATE INDEX idx_biometric_credentials_user ON biometric_credentials(user_id);
CREATE INDEX idx_yubikey_credentials_user ON yubikey_credentials(user_id);
CREATE INDEX idx_yubikey_fido2_credentials_user ON yubikey_fido2_credentials(user_id);