-- AlterTable
ALTER TABLE `trips` ADD COLUMN `voting_status` ENUM('OPEN', 'CLOSED') NOT NULL DEFAULT 'OPEN';

-- AlterTable
ALTER TABLE `vote_options` ADD COLUMN `must_visit` BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN `source` ENUM('MEMBER', 'NEED', 'APP') NOT NULL DEFAULT 'MEMBER';

-- AlterTable
ALTER TABLE `votes` ADD COLUMN `value` INTEGER NOT NULL DEFAULT 1;

-- CreateTable
CREATE TABLE `vote_option_proposers` (
    `option_id` INTEGER NOT NULL,
    `member_id` INTEGER NOT NULL,

    INDEX `vote_option_proposers_member_id_idx`(`member_id`),
    PRIMARY KEY (`option_id`, `member_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `vote_comments` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `option_id` INTEGER NOT NULL,
    `member_id` INTEGER NOT NULL,
    `text` VARCHAR(500) NOT NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    INDEX `vote_comments_option_id_created_at_idx`(`option_id`, `created_at`),
    INDEX `vote_comments_member_id_idx`(`member_id`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `vote_option_proposers` ADD CONSTRAINT `vote_option_proposers_option_id_fkey` FOREIGN KEY (`option_id`) REFERENCES `vote_options`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `vote_option_proposers` ADD CONSTRAINT `vote_option_proposers_member_id_fkey` FOREIGN KEY (`member_id`) REFERENCES `trip_members`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `vote_comments` ADD CONSTRAINT `vote_comments_option_id_fkey` FOREIGN KEY (`option_id`) REFERENCES `vote_options`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `vote_comments` ADD CONSTRAINT `vote_comments_member_id_fkey` FOREIGN KEY (`member_id`) REFERENCES `trip_members`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;


-- Existing proposals keep their proposer.
INSERT INTO `vote_option_proposers` (`option_id`, `member_id`)
SELECT `id`, `added_by_id` FROM `vote_options` WHERE `added_by_id` IS NOT NULL;
