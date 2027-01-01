import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import ExpensesPage from '../pages/ExpensesPage';
import { apiClient } from '../api/apiClient';

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ user: { id: 1, name: 'Admin', role: 'ADMIN' } }),
}));

vi.mock('../api/apiClient', () => ({
  apiClient: {
    listExpenses: vi.fn(),
    listCategories: vi.fn(),
    toggleExpenseApproval: vi.fn(),
  },
}));

describe('ExpensesPage optimistic approval rollback', () => {
  it('rolls back approval status when approve API fails', async () => {
    apiClient.listExpenses.mockResolvedValue({
      items: [{ id: 1, description: 'Uber ride', categoryName: 'Travel', setBy: 'RULE', spentOn: '2026-01-10', amount: '250.00', approved: false }],
      nextCursor: null,
      hasNext: false,
    });
    apiClient.listCategories.mockResolvedValue([]);
    apiClient.toggleExpenseApproval.mockRejectedValue(new Error('Server error'));

    render(
      <MemoryRouter>
        <ExpensesPage />
      </MemoryRouter>
    );

    await screen.findByText('Uber ride');
    fireEvent.click(screen.getByText('Approve'));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('rolled back');
      expect(screen.getByText('Not Approved')).toBeInTheDocument();
    });
  });
});
