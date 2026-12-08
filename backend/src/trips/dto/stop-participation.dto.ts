import { IsBoolean } from 'class-validator';

export class StopParticipationDto {
  @IsBoolean()
  participates!: boolean;
}