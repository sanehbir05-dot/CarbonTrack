-- Reference data: emission factors and incentive rules.
-- NOTE: the factor values are approximate placeholders from docs/MANIT_deploy_integration.md.
-- Verify each one against the cited source and edition before presenting the numbers as real.

INSERT INTO emission_factors (category, scope, unit, value_kg_co2e_per_unit, source, region, year) VALUES
    ('ELECTRICITY',          'SCOPE_2', 'kWh',          0.716000, 'CEA CO2 Baseline Database, grid average (2023)',       'IN',     2023),
    ('ELECTRICITY',          'SCOPE_2', 'kWh',          0.727000, 'CEA CO2 Baseline Database, grid average (2024)',       'IN',     2024),
    ('DIESEL',               'SCOPE_1', 'litre',        2.660000, 'UK DESNZ conversion factors 2023, Fuels',              'GLOBAL', 2023),
    ('PETROL',               'SCOPE_1', 'litre',        2.100000, 'UK DESNZ conversion factors 2023, Fuels',              'GLOBAL', 2023),
    ('NATURAL_GAS',          'SCOPE_1', 'm3',           2.040000, 'UK DESNZ conversion factors 2023, Fuels',              'GLOBAL', 2023),
    ('LPG',                  'SCOPE_1', 'kg',           2.940000, 'UK DESNZ conversion factors 2023, Fuels',              'GLOBAL', 2023),
    ('BUSINESS_TRAVEL_AIR',  'SCOPE_3', 'passenger_km', 0.150000, 'UK DESNZ conversion factors 2023, Business travel (air)',  'GLOBAL', 2023),
    ('BUSINESS_TRAVEL_ROAD', 'SCOPE_3', 'km',           0.170000, 'UK DESNZ conversion factors 2023, Business travel (land)', 'GLOBAL', 2023),
    ('FREIGHT_ROAD',         'SCOPE_3', 'tonne_km',     0.110000, 'UK DESNZ conversion factors 2023, Freighting goods',   'GLOBAL', 2023),
    ('WASTE_LANDFILL',       'SCOPE_3', 'tonne',        450.000000, 'UK DESNZ conversion factors 2023, Waste disposal',   'GLOBAL', 2023);

-- Simulated scheme, not a real government programme.
INSERT INTO incentive_rules (tier, name, min_reduction_pct, credit_points, benefit) VALUES
    ('BRONZE', 'Bronze Green Partner',   5.00, 100, 'Simulated benefit: recognition badge and a listing in the annual green report.'),
    ('SILVER', 'Silver Green Partner',  10.00, 250, 'Simulated benefit: priority access to green financing offers and a reduced audit frequency.'),
    ('GOLD',   'Gold Green Partner',    20.00, 500, 'Simulated benefit: fast-track approvals and a feature in the national green showcase.');
