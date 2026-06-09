import type { CompressionJob, CompressionProfileId, ProblemDetail } from "@/lib/types";

export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL?.replace(/\/$/, "") ?? "http://127.0.0.1:18080";

export async function createCompression(file: File, profile: CompressionProfileId): Promise<CompressionJob> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("profile", profile);

  const response = await fetch(`${API_BASE_URL}/api/videos/compressions`, {
    method: "POST",
    body: formData
  });

  if (!response.ok) {
    throw new Error(await readError(response));
  }

  return response.json() as Promise<CompressionJob>;
}

export function eventsUrl(jobId: string) {
  return `${API_BASE_URL}/api/videos/compressions/${jobId}/events`;
}

export function downloadUrl(job: CompressionJob) {
  if (!job.downloadUrl) {
    return null;
  }
  return `${API_BASE_URL}${job.downloadUrl}`;
}

export async function deleteCompression(jobId: string) {
  await fetch(`${API_BASE_URL}/api/videos/compressions/${jobId}`, {
    method: "DELETE"
  });
}

async function readError(response: Response) {
  try {
    const problem = (await response.json()) as ProblemDetail;
    return problem.detail ?? problem.title ?? `Error ${response.status}`;
  } catch {
    return `Error ${response.status}`;
  }
}
