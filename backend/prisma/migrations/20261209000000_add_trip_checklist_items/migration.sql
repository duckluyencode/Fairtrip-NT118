CREATE TABLE `trip_checklist_items` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `trip_id` INTEGER NOT NULL,
    `title` VARCHAR(120) NOT NULL,
    `checked` BOOLEAN NOT NULL DEFAULT false,

    INDEX `trip_checklist_items_trip_id_idx`(`trip_id`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

ALTER TABLE `trip_checklist_items`
    ADD CONSTRAINT `trip_checklist_items_trip_id_fkey`
    FOREIGN KEY (`trip_id`) REFERENCES `trips`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
