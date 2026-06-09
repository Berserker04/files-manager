"use client";

import {
  AlertCircle,
  CheckCircle2,
  Download,
  FileVideo,
  Loader2,
  RefreshCcw,
  Scissors,
  ShieldCheck,
  SlidersHorizontal,
  Trash2,
  UploadCloud,
  XCircle
} from "lucide-react";
import { useEffect, useMemo, useRef, useState } from "react";
import { Button } from "@/components/ui-button";
import { createCompression, deleteCompression, downloadUrl, eventsUrl } from "@/lib/api";
import { formatBytes, formatDate, formatPercent } from "@/lib/format";
import type { CompressionJob, CompressionProfileId, JobStatus } from "@/lib/types";
import { cn } from "@/lib/utils";

type LocalStatus = "empty" | "validating" | "ready" | "uploading" | JobStatus;

const profiles: Array<{
  id: CompressionProfileId;
  label: string;
  detail: string;
  crf: string;
}> = [
  {
    id: "high",
    label: "Alta calidad",
    detail: "CRF 18, audio 192k",
    crf: "Menor perdida"
  },
  {
    id: "balanced",
    label: "Balanceado",
    detail: "CRF 21, audio 160k",
    crf: "Buen ahorro"
  },
  {
    id: "smaller",
    label: "Maxima reduccion",
    detail: "CRF 24, audio 128k",
    crf: "Mas ligero"
  }
];

const statusLabels: Record<LocalStatus, string> = {
  empty: "Sin archivo",
  validating: "Validando",
  ready: "Listo",
  uploading: "Subiendo",
  queued: "En cola",
  probing: "Validando",
  compressing: "Comprimiendo",
  completed: "Completado",
  failed: "Error",
  canceled: "Cancelado"
};

const sseStatuses: JobStatus[] = ["queued", "probing", "compressing", "completed", "failed", "canceled"];
const terminalStatuses: JobStatus[] = ["completed", "failed", "canceled"];

export function VideoCompressor() {
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [profile, setProfile] = useState<CompressionProfileId>("high");
  const [localStatus, setLocalStatus] = useState<LocalStatus>("empty");
  const [job, setJob] = useState<CompressionJob | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const eventSourceRef = useRef<EventSource | null>(null);

  const effectiveStatus = job?.status ?? localStatus;
  const progress = job?.progress ?? (localStatus === "uploading" ? 4 : 0);
  const canCompress = selectedFile != null && localStatus === "ready";
  const isBusy = ["validating", "uploading", "queued", "probing", "compressing"].includes(effectiveStatus);
  const resultUrl = job ? downloadUrl(job) : null;

  const currentProfile = useMemo(
    () => profiles.find((item) => item.id === profile) ?? profiles[0],
    [profile]
  );

  useEffect(() => {
    return () => {
      eventSourceRef.current?.close();
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  function handleFile(file: File | null) {
    setError(null);
    setJob(null);
    eventSourceRef.current?.close();

    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
      setPreviewUrl(null);
    }

    if (!file) {
      setSelectedFile(null);
      setLocalStatus("empty");
      return;
    }

    setLocalStatus("validating");
    if (!file.type.startsWith("video/")) {
      setSelectedFile(null);
      setLocalStatus("empty");
      setError("Selecciona un archivo de video.");
      return;
    }

    setSelectedFile(file);
    setPreviewUrl(URL.createObjectURL(file));
    setLocalStatus("ready");
  }

  async function handleSubmit() {
    if (!selectedFile) {
      return;
    }
    setError(null);
    setLocalStatus("uploading");
    setJob(null);
    eventSourceRef.current?.close();

    try {
      const created = await createCompression(selectedFile, profile);
      setJob(created);
      setLocalStatus(created.status);
      connectEvents(created.id);
    } catch (uploadError) {
      setLocalStatus("ready");
      setError(uploadError instanceof Error ? uploadError.message : "No se pudo iniciar la compresion.");
    }
  }

  function connectEvents(jobId: string) {
    const source = new EventSource(eventsUrl(jobId));
    eventSourceRef.current = source;

    const handleEvent = (event: MessageEvent) => {
      const nextJob = JSON.parse(event.data) as CompressionJob;
      setJob(nextJob);
      setLocalStatus(nextJob.status);
      if (terminalStatuses.includes(nextJob.status)) {
        source.close();
      }
    };

    source.onmessage = handleEvent;
    sseStatuses.forEach((status) => {
      source.addEventListener(status, (event) => handleEvent(event as MessageEvent));
    });

    source.onerror = () => {
      if (source.readyState === EventSource.CLOSED) {
        return;
      }
      source.close();
      setError("Se perdio la conexion de progreso. Puedes consultar el estado con recargar.");
    };
  }

  async function handleCancel() {
    if (!job) {
      handleFile(null);
      return;
    }
    await deleteCompression(job.id);
    eventSourceRef.current?.close();
    setLocalStatus("canceled");
    setJob((current) =>
      current
        ? {
            ...current,
            status: "canceled",
            message: "Cancelado"
          }
        : current
    );
  }

  function reset() {
    eventSourceRef.current?.close();
    handleFile(null);
    setError(null);
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
  }

  return (
    <main className="min-h-screen px-4 py-5 text-stone-950 sm:px-6 lg:px-8">
      <div className="mx-auto grid w-full max-w-7xl gap-5 lg:grid-cols-[minmax(0,1fr)_380px]">
        <section className="min-w-0 rounded-lg border border-stone-200 bg-white shadow-sm">
          <header className="flex flex-col gap-3 border-b border-stone-200 px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="min-w-0">
              <div className="flex items-center gap-2 text-sm font-semibold text-teal-800">
                <Scissors className="h-4 w-4" aria-hidden />
                Files Manager
              </div>
              <h1 className="mt-1 text-2xl font-bold tracking-normal text-stone-950 sm:text-3xl">
                Compresion de video
              </h1>
            </div>
            <StatusPill status={effectiveStatus} />
          </header>

          <div className="grid gap-5 p-5 xl:grid-cols-[minmax(0,1fr)_320px]">
            <div className="min-w-0 space-y-5">
              <label
                className={cn(
                  "flex min-h-[280px] cursor-pointer flex-col items-center justify-center rounded-lg border-2 border-dashed px-5 py-6 text-center transition-colors",
                  isDragging ? "border-teal-600 bg-teal-50" : "border-stone-300 bg-stone-50 hover:border-teal-500"
                )}
                onDragOver={(event) => {
                  event.preventDefault();
                  setIsDragging(true);
                }}
                onDragLeave={() => setIsDragging(false)}
                onDrop={(event) => {
                  event.preventDefault();
                  setIsDragging(false);
                  handleFile(event.dataTransfer.files.item(0));
                }}
              >
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="video/*"
                  className="sr-only"
                  onChange={(event) => handleFile(event.target.files?.item(0) ?? null)}
                />
                {previewUrl ? (
                  <video
                    src={previewUrl}
                    controls
                    className="aspect-video max-h-[360px] w-full rounded-md bg-black object-contain"
                  />
                ) : (
                  <div className="flex max-w-sm flex-col items-center gap-3">
                    <div className="flex h-14 w-14 items-center justify-center rounded-md bg-teal-700 text-white">
                      <UploadCloud className="h-7 w-7" aria-hidden />
                    </div>
                    <div>
                      <p className="text-base font-semibold text-stone-950">Selecciona un video</p>
                      <p className="mt-1 text-sm text-stone-600">MP4, MOV, WebM y otros formatos comunes.</p>
                    </div>
                  </div>
                )}
              </label>

              <div className="grid gap-3 md:grid-cols-3">
                {profiles.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    className={cn(
                      "rounded-lg border p-4 text-left transition-colors",
                      profile === item.id
                        ? "border-teal-700 bg-teal-50 text-teal-950"
                        : "border-stone-200 bg-white hover:border-stone-300"
                    )}
                    onClick={() => setProfile(item.id)}
                    aria-pressed={profile === item.id}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <p className="font-semibold">{item.label}</p>
                        <p className="mt-1 text-sm text-stone-600">{item.detail}</p>
                      </div>
                      <SlidersHorizontal className="h-4 w-4 text-teal-700" aria-hidden />
                    </div>
                    <p className="mt-4 text-xs font-semibold uppercase text-stone-500">{item.crf}</p>
                  </button>
                ))}
              </div>

              <div className="rounded-lg border border-stone-200 bg-white p-4">
                <div className="mb-3 flex items-center justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-stone-950">Progreso</p>
                    <p className="text-sm text-stone-600">{job?.message ?? statusLabels[effectiveStatus]}</p>
                  </div>
                  <p className="text-sm font-semibold text-stone-900">{formatPercent(progress)}</p>
                </div>
                <div className="h-3 overflow-hidden rounded-full bg-stone-100">
                  <div
                    className={cn(
                      "h-full rounded-full transition-all duration-500",
                      effectiveStatus === "failed" ? "bg-red-600" : "bg-teal-700"
                    )}
                    style={{ width: `${Math.max(0, Math.min(progress, 100))}%` }}
                  />
                </div>
              </div>
            </div>

            <aside className="space-y-4">
              <div className="rounded-lg border border-stone-200 bg-stone-50 p-4">
                <div className="flex items-center gap-2 text-sm font-semibold text-stone-950">
                  <FileVideo className="h-4 w-4 text-teal-700" aria-hidden />
                  Archivo
                </div>
                <dl className="mt-4 space-y-3 text-sm">
                  <InfoRow label="Nombre" value={selectedFile?.name ?? "-"} />
                  <InfoRow label="Peso original" value={formatBytes(selectedFile?.size ?? job?.originalBytes)} />
                  <InfoRow label="Perfil" value={currentProfile.label} />
                  <InfoRow label="Actualizado" value={formatDate(job?.updatedAt)} />
                </dl>
              </div>

              <div className="rounded-lg border border-stone-200 bg-white p-4">
                <div className="flex items-center gap-2 text-sm font-semibold text-stone-950">
                  <ShieldCheck className="h-4 w-4 text-blue-700" aria-hidden />
                  Resultado
                </div>
                <dl className="mt-4 space-y-3 text-sm">
                  <InfoRow label="Peso comprimido" value={formatBytes(job?.compressedBytes)} />
                  <InfoRow label="Ahorro" value={job?.savingsPercent == null ? "-" : formatPercent(job.savingsPercent)} />
                  <InfoRow label="Estado" value={statusLabels[effectiveStatus]} />
                </dl>
                {job?.outputLargerOrEqual ? (
                  <div className="mt-4 rounded-md border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
                    El video ya estaba optimizado.
                  </div>
                ) : null}
              </div>

              {error ? (
                <div className="flex gap-2 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-900">
                  <AlertCircle className="mt-0.5 h-4 w-4 flex-none" aria-hidden />
                  <p>{error}</p>
                </div>
              ) : null}

              <div className="flex flex-col gap-2">
                {resultUrl && effectiveStatus === "completed" ? (
                  <a
                    className="inline-flex h-11 items-center justify-center gap-2 rounded-md bg-teal-700 px-5 text-sm font-semibold text-white transition-colors hover:bg-teal-800"
                    href={resultUrl}
                  >
                    <Download className="h-4 w-4" aria-hidden />
                    Descargar MP4
                  </a>
                ) : (
                  <Button type="button" size="lg" onClick={handleSubmit} disabled={!canCompress || isBusy}>
                    {isBusy ? <Loader2 className="h-4 w-4 animate-spin" aria-hidden /> : <Scissors className="h-4 w-4" aria-hidden />}
                    Comprimir
                  </Button>
                )}

                {isBusy ? (
                  <Button type="button" variant="secondary" size="lg" onClick={handleCancel}>
                    <XCircle className="h-4 w-4" aria-hidden />
                    Cancelar
                  </Button>
                ) : (
                  <Button type="button" variant="secondary" size="lg" onClick={reset}>
                    {effectiveStatus === "completed" ? <RefreshCcw className="h-4 w-4" aria-hidden /> : <Trash2 className="h-4 w-4" aria-hidden />}
                    Nuevo video
                  </Button>
                )}
              </div>
            </aside>
          </div>
        </section>

        <section className="rounded-lg border border-stone-200 bg-white p-5 shadow-sm">
          <div className="flex items-center gap-2 text-sm font-semibold text-stone-950">
            <CheckCircle2 className="h-4 w-4 text-teal-700" aria-hidden />
            Cola local
          </div>
          <div className="mt-5 space-y-3">
            <TimelineItem active={effectiveStatus === "ready"} label="Archivo listo" />
            <TimelineItem active={["uploading", "queued"].includes(effectiveStatus)} label="Trabajo en cola" />
            <TimelineItem active={["probing", "compressing"].includes(effectiveStatus)} label="FFmpeg activo" />
            <TimelineItem active={effectiveStatus === "completed"} label="MP4 disponible" />
          </div>
          <div className="mt-6 rounded-lg bg-teal-50 p-4 text-sm text-teal-950">
            <p className="font-semibold">Salida compatible</p>
            <p className="mt-1 text-teal-900">MP4 con H.264, AAC, y faststart para reproduccion web.</p>
          </div>
        </section>
      </div>
    </main>
  );
}

function StatusPill({ status }: { status: LocalStatus }) {
  const tone =
    status === "failed"
      ? "border-red-200 bg-red-50 text-red-800"
      : status === "completed"
        ? "border-teal-200 bg-teal-50 text-teal-800"
        : "border-stone-200 bg-stone-50 text-stone-700";

  return (
    <span className={cn("inline-flex w-fit items-center gap-2 rounded-full border px-3 py-1 text-sm font-semibold", tone)}>
      <span className="h-2 w-2 rounded-full bg-current" />
      {statusLabels[status]}
    </span>
  );
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-start justify-between gap-4">
      <dt className="text-stone-500">{label}</dt>
      <dd className="min-w-0 max-w-[190px] truncate text-right font-medium text-stone-950" title={value}>
        {value || "-"}
      </dd>
    </div>
  );
}

function TimelineItem({ active, label }: { active: boolean; label: string }) {
  return (
    <div className="flex items-center gap-3">
      <span className={cn("h-3 w-3 rounded-full", active ? "bg-teal-700" : "bg-stone-200")} />
      <span className={cn("text-sm", active ? "font-semibold text-stone-950" : "text-stone-500")}>{label}</span>
    </div>
  );
}
