-- India states/UTs + major cities for campaign audience multi-select dropdowns.

CREATE TABLE IF NOT EXISTS geo_states (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(10)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    country_code    VARCHAR(2)   NOT NULL DEFAULT 'IN',
    sort_order      INT          NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_geo_states_code UNIQUE (code),
    CONSTRAINT uq_geo_states_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS geo_cities (
    id              BIGSERIAL PRIMARY KEY,
    state_id        BIGINT       NOT NULL REFERENCES geo_states (id),
    name            VARCHAR(120) NOT NULL,
    sort_order      INT          NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_geo_cities_state_name UNIQUE (state_id, name)
);

CREATE INDEX IF NOT EXISTS idx_geo_cities_state_id ON geo_cities (state_id);
CREATE INDEX IF NOT EXISTS idx_geo_states_active_sort ON geo_states (active, sort_order, name);
CREATE INDEX IF NOT EXISTS idx_geo_cities_active_sort ON geo_cities (active, sort_order, name);

INSERT INTO geo_states (code, name, sort_order) VALUES
('AN', 'Andaman and Nicobar Islands', 1),
('AP', 'Andhra Pradesh', 2),
('AR', 'Arunachal Pradesh', 3),
('AS', 'Assam', 4),
('BR', 'Bihar', 5),
('CH', 'Chandigarh', 6),
('CT', 'Chhattisgarh', 7),
('DH', 'Dadra and Nagar Haveli and Daman and Diu', 8),
('DL', 'Delhi', 9),
('GA', 'Goa', 10),
('GJ', 'Gujarat', 11),
('HR', 'Haryana', 12),
('HP', 'Himachal Pradesh', 13),
('JK', 'Jammu and Kashmir', 14),
('JH', 'Jharkhand', 15),
('KA', 'Karnataka', 16),
('KL', 'Kerala', 17),
('LA', 'Ladakh', 18),
('LD', 'Lakshadweep', 19),
('MP', 'Madhya Pradesh', 20),
('MH', 'Maharashtra', 21),
('MN', 'Manipur', 22),
('ML', 'Meghalaya', 23),
('MZ', 'Mizoram', 24),
('NL', 'Nagaland', 25),
('OD', 'Odisha', 26),
('PY', 'Puducherry', 27),
('PB', 'Punjab', 28),
('RJ', 'Rajasthan', 29),
('SK', 'Sikkim', 30),
('TN', 'Tamil Nadu', 31),
('TS', 'Telangana', 32),
('TR', 'Tripura', 33),
('UP', 'Uttar Pradesh', 34),
('UK', 'Uttarakhand', 35),
('WB', 'West Bengal', 36)
ON CONFLICT (code) DO NOTHING;

INSERT INTO geo_cities (state_id, name, sort_order)
SELECT s.id, c.name, c.sort_order
FROM geo_states s
JOIN (VALUES
    ('AN', 'Port Blair', 1),
    ('AP', 'Visakhapatnam', 1), ('AP', 'Vijayawada', 2), ('AP', 'Guntur', 3), ('AP', 'Tirupati', 4), ('AP', 'Nellore', 5),
    ('AR', 'Itanagar', 1), ('AR', 'Tawang', 2),
    ('AS', 'Guwahati', 1), ('AS', 'Dibrugarh', 2), ('AS', 'Silchar', 3), ('AS', 'Jorhat', 4),
    ('BR', 'Patna', 1), ('BR', 'Gaya', 2), ('BR', 'Muzaffarpur', 3), ('BR', 'Bhagalpur', 4),
    ('CH', 'Chandigarh', 1),
    ('CT', 'Raipur', 1), ('CT', 'Bhilai', 2), ('CT', 'Bilaspur', 3), ('CT', 'Durg', 4),
    ('DH', 'Silvassa', 1), ('DH', 'Daman', 2), ('DH', 'Diu', 3),
    ('DL', 'New Delhi', 1), ('DL', 'Delhi', 2), ('DL', 'Dwarka', 3), ('DL', 'Rohini', 4),
    ('GA', 'Panaji', 1), ('GA', 'Margao', 2), ('GA', 'Vasco da Gama', 3), ('GA', 'Mapusa', 4),
    ('GJ', 'Ahmedabad', 1), ('GJ', 'Surat', 2), ('GJ', 'Vadodara', 3), ('GJ', 'Rajkot', 4), ('GJ', 'Gandhinagar', 5), ('GJ', 'Bhavnagar', 6),
    ('HR', 'Gurugram', 1), ('HR', 'Faridabad', 2), ('HR', 'Panipat', 3), ('HR', 'Ambala', 4), ('HR', 'Hisar', 5),
    ('HP', 'Shimla', 1), ('HP', 'Dharamshala', 2), ('HP', 'Manali', 3), ('HP', 'Solan', 4),
    ('JK', 'Srinagar', 1), ('JK', 'Jammu', 2), ('JK', 'Anantnag', 3),
    ('JH', 'Ranchi', 1), ('JH', 'Jamshedpur', 2), ('JH', 'Dhanbad', 3), ('JH', 'Bokaro', 4),
    ('KA', 'Bengaluru', 1), ('KA', 'Mysuru', 2), ('KA', 'Mangaluru', 3), ('KA', 'Hubballi', 4), ('KA', 'Belagavi', 5), ('KA', 'Bengaluru Rural', 6),
    ('KL', 'Thiruvananthapuram', 1), ('KL', 'Kochi', 2), ('KL', 'Kozhikode', 3), ('KL', 'Thrissur', 4), ('KL', 'Kannur', 5),
    ('LA', 'Leh', 1), ('LA', 'Kargil', 2),
    ('LD', 'Kavaratti', 1),
    ('MP', 'Bhopal', 1), ('MP', 'Indore', 2), ('MP', 'Gwalior', 3), ('MP', 'Jabalpur', 4), ('MP', 'Ujjain', 5),
    ('MH', 'Mumbai', 1), ('MH', 'Pune', 2), ('MH', 'Nagpur', 3), ('MH', 'Nashik', 4), ('MH', 'Thane', 5), ('MH', 'Aurangabad', 6), ('MH', 'Navi Mumbai', 7),
    ('MN', 'Imphal', 1),
    ('ML', 'Shillong', 1),
    ('MZ', 'Aizawl', 1),
    ('NL', 'Kohima', 1), ('NL', 'Dimapur', 2),
    ('OD', 'Bhubaneswar', 1), ('OD', 'Cuttack', 2), ('OD', 'Rourkela', 3), ('OD', 'Puri', 4),
    ('PY', 'Puducherry', 1), ('PY', 'Karaikal', 2),
    ('PB', 'Ludhiana', 1), ('PB', 'Amritsar', 2), ('PB', 'Jalandhar', 3), ('PB', 'Patiala', 4), ('PB', 'Mohali', 5),
    ('RJ', 'Jaipur', 1), ('RJ', 'Jodhpur', 2), ('RJ', 'Udaipur', 3), ('RJ', 'Kota', 4), ('RJ', 'Ajmer', 5), ('RJ', 'Bikaner', 6),
    ('SK', 'Gangtok', 1),
    ('TN', 'Chennai', 1), ('TN', 'Coimbatore', 2), ('TN', 'Madurai', 3), ('TN', 'Tiruchirappalli', 4), ('TN', 'Salem', 5), ('TN', 'Tirunelveli', 6),
    ('TS', 'Hyderabad', 1), ('TS', 'Warangal', 2), ('TS', 'Nizamabad', 3), ('TS', 'Karimnagar', 4),
    ('TR', 'Agartala', 1),
    ('UP', 'Lucknow', 1), ('UP', 'Kanpur', 2), ('UP', 'Varanasi', 3), ('UP', 'Agra', 4), ('UP', 'Noida', 5), ('UP', 'Ghaziabad', 6), ('UP', 'Prayagraj', 7),
    ('UK', 'Dehradun', 1), ('UK', 'Haridwar', 2), ('UK', 'Nainital', 3), ('UK', 'Rishikesh', 4),
    ('WB', 'Kolkata', 1), ('WB', 'Howrah', 2), ('WB', 'Durgapur', 3), ('WB', 'Asansol', 4), ('WB', 'Siliguri', 5)
) AS c(state_code, name, sort_order) ON s.code = c.state_code
ON CONFLICT (state_id, name) DO NOTHING;
