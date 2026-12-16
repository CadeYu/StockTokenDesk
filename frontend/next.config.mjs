const origin = new URL(process.env.JAVA_API_ORIGIN || 'http://127.0.0.1:8080').origin;
export default {
  async rewrites() {
    return [{ source: '/api/:path*', destination: `${origin}/api/:path*` }];
  }
};
