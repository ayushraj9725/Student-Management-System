/** @type {import('next').NextConfig} */
// Dynamically reads BACKEND_INTERNAL_URL (or legacy BACKEND_URL):
// - Localhost Development: defaults to 'http://127.0.0.1:8085' (IPv4 127.0.0.1 avoids Windows Node ::1 ECONNREFUSED)
// - Vercel Dev/Testing: set BACKEND_INTERNAL_URL=https://<render-service>.onrender.com
// - Production: set BACKEND_INTERNAL_URL=https://<aws-alb-or-api-domain>
const BACKEND_URL = process.env.BACKEND_INTERNAL_URL || process.env.BACKEND_URL || 'http://127.0.0.1:8085';

const nextConfig = {
  reactStrictMode: true,
  devIndicators: false,
  async rewrites() {
    return [
      {
        source: '/api/:path*',
        destination: `${BACKEND_URL}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
