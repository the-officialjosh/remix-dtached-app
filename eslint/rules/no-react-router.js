/**
 * dtached/no-react-router
 *
 * Bans all imports from react-router, react-router-dom, and @remix-run/react.
 * Dtached uses tab-based routing in App.tsx via window.history.pushState.
 * There is no React Router or Remix routing.
 *
 * Steering reference: #frontend-agent, #architecture-patterns
 */

module.exports = {
  meta: {
    type: 'problem',
    docs: {
      description: 'Ban react-router and Remix routing imports — Dtached uses tab-based routing',
      category: 'Architecture',
    },
    schema: [],
    messages: {
      noReactRouter:
        'Do not import from "{{source}}". Dtached uses tab-based routing in App.tsx (setActiveTab + window.history.pushState). See #architecture-patterns.',
    },
  },

  create(context) {
    const bannedPackages = [
      'react-router',
      'react-router-dom',
      '@remix-run/react',
      '@remix-run/node',
      '@remix-run/server-runtime',
    ];

    return {
      ImportDeclaration(node) {
        const source = node.source.value;
        if (bannedPackages.some(pkg => source === pkg || source.startsWith(pkg + '/'))) {
          context.report({
            node,
            messageId: 'noReactRouter',
            data: { source },
          });
        }
      },

      // Also catch dynamic imports: import('react-router-dom')
      CallExpression(node) {
        if (node.callee.type !== 'Import') return;
        const arg = node.arguments[0];
        if (!arg || arg.type !== 'Literal' || typeof arg.value !== 'string') return;

        if (bannedPackages.some(pkg => arg.value === pkg || arg.value.startsWith(pkg + '/'))) {
          context.report({
            node,
            messageId: 'noReactRouter',
            data: { source: arg.value },
          });
        }
      },
    };
  },
};
