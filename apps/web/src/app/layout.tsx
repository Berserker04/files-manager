import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Files Manager",
  description: "Comprime videos en MP4 con FFmpeg y calidad visual alta."
};

export default function RootLayout({
  children
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="es">
      <body>{children}</body>
    </html>
  );
}
