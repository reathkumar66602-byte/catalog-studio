FROM node:20-alpine
WORKDIR /app

COPY services/labels-pdf-service/package.json services/labels-pdf-service/package-lock.json ./
RUN npm ci --omit=dev

COPY services/labels-pdf-service/src ./src
COPY catalog-studio-dashboard/src/features/labels/pdf ./crop

ENV PORT=8092
ENV NODE_ENV=production
ENV CROP_MODULE=/app/crop/cropLabels.ts
EXPOSE 8092
CMD ["npx", "tsx", "src/server.ts"]
