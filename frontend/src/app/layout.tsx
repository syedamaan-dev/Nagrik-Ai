import type { Metadata } from "next";
import "./globals.css";
import { Navbar } from "@/components/Navbar";

export const metadata: Metadata = {
  title: "NAGRIK — Decision-Safe Voice Journey Engine",
  description:
    "Built by TEAM TEKMAAN for EY Techathon 7.0. Don't just understand the citizen. Verify the consequences before acting.",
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
