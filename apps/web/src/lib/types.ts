export type CompressionProfileId = "high" | "balanced" | "smaller";

export type JobStatus =
  | "queued"
  | "probing"
  | "compressing"
  | "completed"
  | "failed"
  | "canceled";

export type CompressionJob = {
  id: string;
  originalFilename: string;
  profile: CompressionProfileId;
  profileLabel: string;
  status: JobStatus;
  originalBytes: number;
  compressedBytes: number | null;
  progress: number;
  message: string;
  createdAt: string;
  updatedAt: string;
  finishedAt: string | null;
  outputLargerOrEqual: boolean;
  savingsPercent: number | null;
  downloadUrl: string | null;
};

export type ProblemDetail = {
  title?: string;
  detail?: string;
  status?: number;
};
