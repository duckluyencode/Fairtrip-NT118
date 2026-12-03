
-- AlterTable
ALTER TABLE `trips` ADD COLUMN `arrival_minute` INTEGER NULL,
    ADD COLUMN `arrival_place` VARCHAR(200) NULL,
    ADD COLUMN `departure_hub` ENUM('AIRPORT', 'STATION', 'OTHER') NULL,
    ADD COLUMN `departure_minute` INTEGER NULL,
    ADD COLUMN `departure_place` VARCHAR(200) NULL,
    ADD COLUMN `transport` ENUM('MOTORBIKE', 'CAR', 'WALK') NOT NULL DEFAULT 'MOTORBIKE';

-- AlterTable
ALTER TABLE `trip_members` ADD COLUMN `audience` ENUM('ADULT', 'STUDENT', 'CHILD', 'SENIOR') NOT NULL DEFAULT 'ADULT';

-- CreateTable
CREATE TABLE `trip_companions` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `trip_id` INTEGER NOT NULL,
    `member_id` INTEGER NOT NULL,
    `name` VARCHAR(50) NOT NULL,
    `audience` ENUM('ADULT', 'STUDENT', 'CHILD', 'SENIOR') NOT NULL,
    `age` INTEGER NULL,

    INDEX `trip_companions_trip_id_idx`(`trip_id`),
    INDEX `trip_companions_member_id_idx`(`member_id`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `trip_companions` ADD CONSTRAINT `trip_companions_trip_id_fkey` FOREIGN KEY (`trip_id`) REFERENCES `trips`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_companions` ADD CONSTRAINT `trip_companions_member_id_fkey` FOREIGN KEY (`member_id`) REFERENCES `trip_members`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

