import { expect, test } from "@playwright/test";

const baseJob = {
  id: "00000000-0000-0000-0000-000000000001",
  originalFilename: "clip.mp4",
  profile: "smaller",
  profileLabel: "Maxima reduccion",
  originalBytes: 100,
  createdAt: "2026-06-06T00:00:00Z",
  updatedAt: "2026-06-06T00:00:00Z",
  finishedAt: null,
  outputLargerOrEqual: false,
  savingsPercent: null,
  downloadUrl: null
};

test("renders the compression workspace", async ({ page }) => {
  await page.goto("/");

  await expect(page.getByRole("heading", { name: "Compresion de video" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Alta calidad" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Comprimir" })).toBeDisabled();
  await expect(page.getByText("MP4 con H.264")).toBeVisible();
});

test("validates non-video files", async ({ page }) => {
  await page.goto("/");

  const chooserPromise = page.waitForEvent("filechooser");
  await page.getByText("Selecciona un video").click();
  const chooser = await chooserPromise;
  await chooser.setFiles({
    name: "notes.mp4",
    mimeType: "text/plain",
    buffer: Buffer.from("not a video")
  });

  await expect(page.getByText("Selecciona un archivo de video.")).toBeVisible();
});

test("updates from named compression SSE events", async ({ page }) => {
  const queuedJob = {
    ...baseJob,
    status: "queued",
    compressedBytes: null,
    progress: 0,
    message: "En cola"
  };
  const completedJob = {
    ...baseJob,
    status: "completed",
    compressedBytes: 70,
    progress: 100,
    message: "Completado",
    updatedAt: "2026-06-06T00:00:01Z",
    finishedAt: "2026-06-06T00:00:01Z",
    savingsPercent: 30,
    downloadUrl: "/api/videos/compressions/00000000-0000-0000-0000-000000000001/download"
  };

  await page.route("http://127.0.0.1:18080/api/videos/compressions", async (route) => {
    await route.fulfill({
      status: 201,
      contentType: "application/json",
      body: JSON.stringify(queuedJob)
    });
  });

  await page.route("http://127.0.0.1:18080/api/videos/compressions/00000000-0000-0000-0000-000000000001/events", async (route) => {
    await route.fulfill({
      status: 200,
      headers: {
        "Content-Type": "text/event-stream"
      },
      body: `event: completed\ndata: ${JSON.stringify(completedJob)}\n\n`
    });
  });

  await page.goto("/");
  await page.locator('input[type="file"]').setInputFiles({
    name: "clip.mp4",
    mimeType: "video/mp4",
    buffer: Buffer.from("fake video")
  });

  await page.getByRole("button", { name: "Maxima reduccion" }).click();
  await page.getByRole("button", { name: "Comprimir" }).click();

  await expect(page.getByRole("link", { name: "Descargar MP4" })).toBeVisible();
  await expect(page.getByText("Se perdio la conexion de progreso")).not.toBeVisible();
});
