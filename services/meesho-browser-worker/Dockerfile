FROM mcr.microsoft.com/playwright:v1.49.1-jammy
WORKDIR /app

# Keep Playwright npm package pinned to the image browser revision.
COPY package.json ./
RUN npm install --omit=dev \
  && node -e "require('playwright'); console.log('playwright ok', require('playwright/package.json').version)" \
  && ls -la /ms-playwright | head -20

COPY src ./src
ENV PORT=8091
ENV NODE_ENV=production
ENV PLAYWRIGHT_BROWSERS_PATH=/ms-playwright
EXPOSE 8091
CMD ["node", "src/server.js"]
