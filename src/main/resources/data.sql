-- ---------------------------------------------------------------------------
-- Preloaded fleet. Uploaded mixed so every rule can be seen in action:
--   * BOX-0006 / BOX-0007 sit below 25% battery, so they never appear as available
--   * BOX-0004 is loaded to its exact limit, so it has no room left
--   * BOX-0008 / BOX-0009 / BOX-0010 are mid-delivery and cannot take items
-- ---------------------------------------------------------------------------

INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0001', 500, 100, 'IDLE');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0002', 400, 90, 'IDLE');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0003', 300, 75, 'LOADING');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0004', 500, 60, 'LOADED');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0005', 250, 45, 'IDLE');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0006', 500, 20, 'IDLE');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0007', 350, 10, 'IDLE');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0008', 500, 80, 'DELIVERING');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0009', 450, 55, 'DELIVERED');
INSERT INTO boxes (txref, weight_limit, battery_capacity, state) VALUES ('BOX-0010', 200, 100, 'RETURNING');

INSERT INTO items (name, weight, code, box_id)
VALUES ('Camera_Lens', 150, 'CAM_001', (SELECT id FROM boxes WHERE txref = 'BOX-0003'));
INSERT INTO items (name, weight, code, box_id)
VALUES ('Micro-SD', 20, 'SD_064', (SELECT id FROM boxes WHERE txref = 'BOX-0003'));

INSERT INTO items (name, weight, code, box_id)
VALUES ('Medical_Kit', 500, 'MED_001', (SELECT id FROM boxes WHERE txref = 'BOX-0004'));

INSERT INTO items (name, weight, code, box_id)
VALUES ('Vaccine_Vial', 120, 'VAC_2024', (SELECT id FROM boxes WHERE txref = 'BOX-0008'));
INSERT INTO items (name, weight, code, box_id)
VALUES ('Cold-Pack', 80, 'CP_01', (SELECT id FROM boxes WHERE txref = 'BOX-0008'));
INSERT INTO items (name, weight, code, box_id)
VALUES ('Blood_Sample', 60, 'BLD_9', (SELECT id FROM boxes WHERE txref = 'BOX-0009'));
