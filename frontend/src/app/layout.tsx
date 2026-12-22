import type { Metadata } from "next";
import "./globals.css";
import { Navbar } from "@/components/Navbar";

export const metadata: Metadata = {
  title: "NAGRIK — Decision-Safe Voice Journey Engine",
  description:
    "Voice-first service preparation with a deterministic Journey-Impact Gate that clarifies consequential uncertainty and refers when rules are unverified.",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en">
      <body className="min-h-screen antialiased">
        <Navbar />
        <main>{children}</main>
      </body>
    </html>
  );
}
