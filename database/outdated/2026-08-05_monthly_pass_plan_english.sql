SET XACT_ABORT ON;
BEGIN TRANSACTION;

UPDATE dbo.Monthly_pass_plan
SET plan_name = CASE plan_id
        WHEN 1 THEN N'Monthly Motorbike Pass - All Areas'
        WHEN 2 THEN N'Monthly Sedan Pass - Floor 2 (B1, B2)'
        WHEN 3 THEN N'Monthly SUV / Truck Pass - Floor 3 (C1)'
    END,
    description = CASE plan_id
        WHEN 1 THEN N'Monthly pass for motorbikes, valid on every floor in the building'
        WHEN 2 THEN N'Monthly pass for 4-5 seat sedans in the Floor 2 parking area'
        WHEN 3 THEN N'Monthly pass for SUVs and large vehicles in the Floor 3 parking area'
    END
WHERE plan_id IN (1, 2, 3);

COMMIT TRANSACTION;
