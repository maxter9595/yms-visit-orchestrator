import './globals.css';

export const metadata = {
  title: 'YMS Visit Orchestrator — генплан РЦ',
  description: 'Визуализация транспортных визитов на генплане распределительного центра',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ru">
      <body className="antialiased">{children}</body>
    </html>
  );
}
