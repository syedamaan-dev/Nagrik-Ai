import type { Metadata } from "next";
import "./globals.css";
import { Navbar } from "@/components/Navbar";
import { LanguageProvider } from "@/lib/i18n";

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
        <LanguageProvider>
          <Navbar />
          <main>{children}</main>
        </LanguageProvider>
      </body>
    </html>
  );
}
