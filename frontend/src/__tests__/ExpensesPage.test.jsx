import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import ExpensesPage from '../pages/ExpensesPage';
import { apiClient } from '../api/apiClient';

vi.mock('../api/apiClient', () => ({
  apiClient: {
    listExpenses: vi.fn(),
    listCategories: vi.fn(),
    deleteExpense: vi.fn(),
  },
}));

describe('ExpensesPage optimistic delete rollback', () => {
  it('rolls back item when delete API fails', async () => {
    apiClient.listExpenses.mockResolvedValue({
      items: [{ id: 1, description: 'Uber ride', categoryName: 'Travel', setBy: 'RULE', spentOn: '2026-01-10', amount: '250.00' }],
      nextCursor: null,
      hasNext: false,
    });
    apiClient.listCategories.mockResolvedValue([]);
    apiClient.deleteExpense.mockRejectedValue(new Error('Server error'));

    render(
      <MemoryRouter>
        <ExpensesPage />
      </MemoryRouter>
    );

    await screen.findByText('Uber ride');
    fireEvent.click(screen.getByText('Delete'));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('rolled back');
      expect(screen.getByText('Uber ride')).toBeInTheDocument();
    });
  });
});
