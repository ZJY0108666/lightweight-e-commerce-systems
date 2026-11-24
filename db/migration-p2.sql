-- P2 营养目标订阅：健康档案新增「控糖」目标
USE ec_platform;

ALTER TABLE `health_profiles`
  MODIFY `goal` enum('BALANCED','FAT_LOSS','MUSCLE_GAIN','SUGAR_CONTROL') NOT NULL;
