-- CreateTable
CREATE TABLE `trip_needs` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `trip_id` INTEGER NOT NULL,
    `member_id` INTEGER NOT NULL,
    `category` ENUM('SCENIC', 'FOOD', 'FUN', 'CULTURE', 'SHOPPING', 'RELAX', 'EXPERIENCE', 'OTHER') NOT NULL,
    `text` VARCHAR(200) NOT NULL,
    `time_hint` VARCHAR(50) NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    INDEX `trip_needs_trip_id_idx`(`trip_id`),
    INDEX `trip_needs_member_id_idx`(`member_id`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `trip_needs` ADD CONSTRAINT `trip_needs_trip_id_fkey` FOREIGN KEY (`trip_id`) REFERENCES `trips`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_needs` ADD CONSTRAINT `trip_needs_member_id_fkey` FOREIGN KEY (`member_id`) REFERENCES `trip_members`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

