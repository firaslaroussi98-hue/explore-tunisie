# Provider Portal - Explore Tunisia

A comprehensive provider management application for activity providers on the Explore Tunisia tourism marketplace.

## Features

- **Dashboard**: Overview of bookings, revenue, ratings, and quick actions
- **Provider Profile**: Business information management and verification
- **Activities Management**: Create, edit, and manage activities with multi-step form
- **Media Management**: Upload and manage activity photos
- **Schedule Management**: Create and manage activity schedules
- **Bookings**: View and manage customer bookings with export functionality
- **Reviews**: View and respond to customer reviews
- **Analytics**: Visualize booking trends, revenue, and customer demographics

## Tech Stack

- React 18 with TypeScript (strict mode)
- Vite for build tooling
- TanStack Query for server state management
- React Router for routing
- React Hook Form with Zod validation
- Keycloak for authentication
- Recharts for data visualization
- Lucide React for icons

## Getting Started

### Prerequisites

- Node.js 18+ and npm
- Running Keycloak instance
- Running backend API

### Installation

```bash
# Install dependencies
npm install

# Copy environment variables
cp .env.example .env

# Update .env with your configuration
```

### Development

```bash
# Start development server
npm run dev

# Type check
npm run type-check

# Lint
npm run lint

# Build for production
npm run build

# Preview production build
npm run preview
```

## Project Structure

```
src/
├── app/
│   ├── layouts/          # Layout components
│   ├── providers/        # Context providers
│   └── router/           # Route configuration
├── features/
│   ├── activities/       # Activity management
│   ├── analytics/        # Analytics and reporting
│   ├── bookings/         # Booking management
│   ├── dashboard/        # Dashboard overview
│   ├── profile/          # Provider profile
│   └── reviews/          # Review management
├── components/
│   ├── layout/           # Layout components (Sidebar)
│   └── ui/               # Reusable UI components
├── lib/
│   ├── api/              # API client and endpoints
│   ├── auth/             # Authentication (Keycloak)
│   ├── validation/       # Form validation schemas
│   └── utils.ts          # Utility functions
├── types/                # TypeScript type definitions
└── main.tsx              # Application entry point
```

## Environment Variables

- `VITE_API_BASE_URL`: Backend API URL
- `VITE_KEYCLOAK_URL`: Keycloak server URL
- `VITE_KEYCLOAK_REALM`: Keycloak realm name
- `VITE_KEYCLOAK_CLIENT_ID`: Keycloak client ID

## Authentication

The application uses Keycloak for authentication with the following requirements:
- Users must have the `PROVIDER` realm role
- PKCE flow is enabled for enhanced security
- Tokens are automatically refreshed

## API Integration

All API endpoints are defined in `src/lib/api/index.ts`:
- Provider profile management
- Activity CRUD operations
- Schedule management
- Booking retrieval
- Review management
- Analytics data
- Media upload (presigned URLs)

## Building for Production

```bash
npm run build
```

The production build will be output to the `dist/` directory.

## License

Proprietary - Explore Tunisia
