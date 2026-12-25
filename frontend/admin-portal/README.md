# Admin Portal - Explore Tunisia

Administrative back-office application for managing the Explore Tunisia platform.

## Features

- **Dashboard**: Platform metrics and overview
- **Provider Management**: Verification queue and provider administration
- **Activity Moderation**: Content review and approval workflow
- **Booking Management**: Support actions and refund processing
- **User Management**: Role assignment and account management
- **Review Moderation**: Content moderation and reporting
- **Reports**: Content reports and fraud alerts
- **Reference Data**: Categories and destinations CRUD
- **Audit Log**: Complete audit trail of admin actions
- **Analytics**: Platform metrics and performance dashboards

## Tech Stack

- React 18
- TypeScript (strict mode)
- Vite
- TanStack Query (React Query)
- React Router v6
- i18next (multi-language support)
- Keycloak (authentication)
- Recharts (data visualization)
- Lucide React (icons)

## Getting Started

### Prerequisites

- Node.js 18+
- npm or yarn

### Installation

```bash
# Install dependencies
npm install

# Copy environment file
cp .env.example .env

# Update environment variables
# Edit .env with your configuration
```

### Environment Variables

```env
VITE_API_BASE_URL=http://localhost:8080/api
VITE_KEYCLOAK_URL=http://localhost:8180
VITE_KEYCLOAK_REALM=explore-tunisia
VITE_KEYCLOAK_CLIENT_ID=admin-portal
```

### Development

```bash
# Start development server
npm run dev

# Access at http://localhost:3002
```

### Build

```bash
# Type check
npm run type-check

# Build for production
npm run build

# Preview production build
npm run preview
```

## Project Structure

```
src/
├── app/
│   ├── router/        # Application routing
│   ├── providers/     # React context providers
│   ├── layouts/       # Layout components
│   └── App.tsx
├── features/
│   ├── dashboard/     # Dashboard pages
│   ├── providers/     # Provider management
│   ├── activities/    # Activity moderation
│   ├── bookings/      # Booking management
│   ├── users/         # User management
│   ├── reviews/       # Review moderation
│   ├── reports/       # Reports management
│   ├── config/        # Configuration pages
│   ├── audit/         # Audit log
│   └── analytics/     # Analytics dashboard
├── components/
│   └── ui/           # Reusable UI components
├── lib/
│   ├── api/          # API client and endpoints
│   └── auth/         # Authentication utilities
├── i18n/             # Internationalization
└── types/            # TypeScript type definitions
```

## Key Workflows

### Provider Verification
1. Review provider documents and business details
2. Approve or reject with feedback
3. Verification events trigger email notifications

### Activity Moderation
1. Review activity content and compliance
2. Approve for publication or reject with feedback
3. Suspend published activities if needed

### Refund Processing
1. Review cancellation request details
2. Verify refund policy compliance
3. Approve refund amount
4. Track refund status through payment system

## Security

- Keycloak SSO integration
- Role-based access control (ADMIN role required)
- Action confirmation dialogs for destructive operations
- Complete audit logging of all administrative actions
- Token refresh handling

## Multi-Language Support

Supported languages:
- English (en)
- Arabic (ar)
- French (fr)

Language files located in `src/i18n/locales/`

## License

Proprietary - Explore Tunisia Platform
