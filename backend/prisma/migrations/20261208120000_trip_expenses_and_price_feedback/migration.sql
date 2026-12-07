-- CreateTable
CREATE TABLE `trip_expenses` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `trip_id` INTEGER NOT NULL,
    `payer_member_id` INTEGER NOT NULL,
    `place_id` INTEGER NULL,
    `title` VARCHAR(120) NOT NULL,
    `amount` INTEGER NOT NULL,
    `occurred_at` DATETIME(3) NOT NULL,
    `category` ENUM('GENERAL', 'TRANSPORT') NOT NULL DEFAULT 'GENERAL',
    `source` ENUM('MANUAL', 'ESTIMATED') NOT NULL DEFAULT 'MANUAL',
    `settlement_id` INTEGER NULL,

    INDEX `trip_expenses_trip_id_settlement_id_occurred_at_idx`(`trip_id`, `settlement_id`, `occurred_at`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `trip_expense_shares` (
    `expense_id` INTEGER NOT NULL,
    `member_id` INTEGER NOT NULL,
    `amount` INTEGER NOT NULL,

    INDEX `trip_expense_shares_member_id_idx`(`member_id`),
    PRIMARY KEY (`expense_id`, `member_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `trip_settlements` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `trip_id` INTEGER NOT NULL,
    `cutoff_at` DATETIME(3) NOT NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    INDEX `trip_settlements_trip_id_created_at_idx`(`trip_id`, `created_at`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `trip_settlement_transfers` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `settlement_id` INTEGER NOT NULL,
    `from_member_id` INTEGER NOT NULL,
    `to_member_id` INTEGER NOT NULL,
    `amount` INTEGER NOT NULL,
    `paid_at` DATETIME(3) NULL,

    INDEX `trip_settlement_transfers_settlement_id_idx`(`settlement_id`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `place_price_feedback` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `place_id` INTEGER NOT NULL,
    `user_id` INTEGER NOT NULL,
    `kind` ENUM('UPDATE', 'REPORT') NOT NULL,
    `amount_per_person` INTEGER NULL,
    `reason` VARCHAR(500) NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    INDEX `place_price_feedback_place_id_created_at_idx`(`place_id`, `created_at`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `stop_participation_preferences` (
    `member_id` INTEGER NOT NULL,
    `place_id` INTEGER NOT NULL,
    `participates` BOOLEAN NOT NULL,

    INDEX `stop_participation_preferences_place_id_idx`(`place_id`),
    PRIMARY KEY (`member_id`, `place_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `trip_expenses` ADD CONSTRAINT `trip_expenses_trip_id_fkey` FOREIGN KEY (`trip_id`) REFERENCES `trips`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_expenses` ADD CONSTRAINT `trip_expenses_settlement_id_fkey` FOREIGN KEY (`settlement_id`) REFERENCES `trip_settlements`(`id`) ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_expenses` ADD CONSTRAINT `trip_expenses_place_id_fkey` FOREIGN KEY (`place_id`) REFERENCES `places`(`id`) ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_expense_shares` ADD CONSTRAINT `trip_expense_shares_expense_id_fkey` FOREIGN KEY (`expense_id`) REFERENCES `trip_expenses`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_settlements` ADD CONSTRAINT `trip_settlements_trip_id_fkey` FOREIGN KEY (`trip_id`) REFERENCES `trips`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `trip_settlement_transfers` ADD CONSTRAINT `trip_settlement_transfers_settlement_id_fkey` FOREIGN KEY (`settlement_id`) REFERENCES `trip_settlements`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `place_price_feedback` ADD CONSTRAINT `place_price_feedback_place_id_fkey` FOREIGN KEY (`place_id`) REFERENCES `places`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `place_price_feedback` ADD CONSTRAINT `place_price_feedback_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `stop_participation_preferences` ADD CONSTRAINT `stop_participation_preferences_member_id_fkey` FOREIGN KEY (`member_id`) REFERENCES `trip_members`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `stop_participation_preferences` ADD CONSTRAINT `stop_participation_preferences_place_id_fkey` FOREIGN KEY (`place_id`) REFERENCES `places`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
