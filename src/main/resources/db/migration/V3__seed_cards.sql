-- Cartões de exemplo, um por cenário da regra de cartão:
-- K1 e K2 ativos (aprovam), K3 bloqueado (05), K4 cancelado (05), K5 vencido (54).
INSERT INTO cards (token, status, expiry_month, expiry_year, issuer_id)
VALUES ('tok_01J9Y7C3D4E5F6G7H8J9K0M1N1', 'ACTIVE',    12, 2030, 'iss_banco_alfa'),
       ('tok_01J9Y7C3D4E5F6G7H8J9K0M1N2', 'ACTIVE',     6, 2029, 'iss_banco_beta'),
       ('tok_01J9Y7C3D4E5F6G7H8J9K0M1N3', 'BLOCKED',   12, 2030, 'iss_banco_alfa'),
       ('tok_01J9Y7C3D4E5F6G7H8J9K0M1N4', 'CANCELLED', 12, 2030, 'iss_banco_beta'),
       ('tok_01J9Y7C3D4E5F6G7H8J9K0M1N5', 'ACTIVE',     1, 2024, 'iss_banco_alfa');
