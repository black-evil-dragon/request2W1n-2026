import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import sassDts from 'vite-plugin-sass-dts'
import path from 'path'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const isDebug = mode === 'development'

  return {
    server: {
      host: '0.0.0.0',
      port: 5173,
      hmr: {
        clientPort: 5173
      },
      watch: {
        usePolling: !!isDebug,
        interval: 1000
      },
      sourcemap: isDebug,
    },

    resolve: {
      alias: {
        "@app": path.resolve(__dirname, "./src/app"),
        "@shared": path.resolve(__dirname, "./src/shared"),
        "@entities": path.resolve(__dirname, "./src/entities"),
        "@features": path.resolve(__dirname, "./src/features"),
        "@widgets": path.resolve(__dirname, "./src/widgets"),
        "@pages": path.resolve(__dirname, "./src/pages"),

        "@styles": path.resolve(__dirname, "./src/app/styles"),
      },
      extensions: ['.ts', '.tsx', '.js', '.jsx', '.json', '.scss', '.css']
    },



    plugins: [
      react(),
      sassDts(),
      tailwindcss()
    ],



    css: {
      preprocessorOptions: {
        scss: {
          api: 'modern-compiler',
          sassOptions: {
            loadPaths: [path.resolve(__dirname, 'node_modules')],
          },
        //   additionalData: `
        //   @use "@app/styles/globals.scss" as *;
        // `
        }
      },
      modules: {
        generateScopedName: isDebug ? '[name]__[local]' : '[hash:base64:8]',
        localsConvention: 'camelCase'
      },
    },


    build: {
      minify: 'esbuild',
      target: 'esnext',

      rollupOptions: {
        output: {
          manualChunks(id) {
            if (id.includes('node_modules')) {

              if (
                id.includes('gsap') ||
                id.includes('swiper') ||
                id.includes('emotion') ||
                id.includes('react-icons')
              ) {
                return 'vendor-ui';
              }


              if (id.includes('@reduxjs/toolkit') || id.includes('react-redux') || id.includes('redux')) {
                return 'vendor-redux';
              }


              if (
                id.includes('react-hook-form') ||
                id.includes('@hookform/resolvers') ||
                id.includes('zod')
              ) {
                return 'vendor-forms';
              }


              if (
                id.includes('react/') ||
                id.includes('react-dom/') ||
                id.includes('react-router-dom') ||
                id.includes('react-router') ||
                id.includes('scheduler')
              ) {
                return 'vendor-react';
              }


              return 'vendor-others';
            }
          }
        }
      },
    },
  }
})
