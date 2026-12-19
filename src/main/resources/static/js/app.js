
const API_BASE = "/api";

// Common API request handler
async function apiRequest(url, options = {}) {
    let response;

    try {
        response = await fetch(API_BASE + url, {
            ...options,
            headers: {
                "Content-Type": "application/json",
                ...(options.headers || {})
            }
        });
    } catch {
        throw new Error(
            "Unable to connect to the server. Please check whether the backend is running."
        );
    }

    const text = await response.text();

    let data = null;

    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }

    if (!response.ok) {
        const message =
            data?.message ||
            data?.error ||
            (typeof data === "string" ? data : null) ||
            `Request failed with status ${response.status}`;

        throw new Error(message);
    }

    return data;
}

// Safely display text returned by the backend
function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, character => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#039;"
    })[character]);
}

// Format currency
function formatCurrency(amount) {
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR"
    }).format(Number(amount || 0));
}

// Display transaction messages
function showMessage(message, type = "success") {
    const element = document.getElementById("transactionMessage");

    if (!element) {
        console.error(message);
        return;
    }

    element.textContent = message;
    element.className = `message ${type}`;
}

// Validate transaction amount
function validateAmount(amount) {
    if (!Number.isFinite(amount) || amount <= 0) {
        throw new Error("Amount must be greater than zero.");
    }

    const difference = Math.abs(
        amount * 100 - Math.round(amount * 100)
    );

    if (difference > 0.0000001) {
        throw new Error(
            "Amount cannot have more than 2 decimal places."
        );
    }
}

// Prevent duplicate form submissions
function startFormSubmission(form) {
    if (form.dataset.submitting === "true") {
        return false;
    }

    form.dataset.submitting = "true";

    const button = form.querySelector('button[type="submit"]');

    if (button) {
        button.dataset.originalText = button.textContent;
        button.disabled = true;
        button.textContent = "Processing...";
    }

    return true;
}

// Restore form button after submission
function finishFormSubmission(form) {
    const button = form.querySelector('button[type="submit"]');

    if (button) {
        button.disabled = false;

        if (button.dataset.originalText) {
            button.textContent = button.dataset.originalText;
            delete button.dataset.originalText;
        }
    }

    delete form.dataset.submitting;
}

// Refresh dashboard without misreporting a successful transaction
async function refreshAfterOperation(operationName) {
    try {
        await refreshData();
    } catch (error) {
        console.error("Dashboard refresh failed:", error);

        showMessage(
            `${operationName} completed, but dashboard refresh failed. Please reload the page.`,
            "error"
        );
    }
}

// Load customers
async function loadCustomers() {
    const customers = await apiRequest("/customers");

    const table = document.getElementById("customerTableBody");

    table.innerHTML = customers.map(customer => `
        <tr>
            <td>${escapeHTML(customer.id)}</td>
            <td>${escapeHTML(customer.fullName)}</td>
            <td>${escapeHTML(customer.email)}</td>
            <td>${escapeHTML(customer.phoneNumber || "-")}</td>
        </tr>
    `).join("");

    document.getElementById("totalCustomers").textContent =
        customers.length;
}

// Load accounts
async function loadAccounts() {
    const customers = await apiRequest("/customers");

    const accounts = await Promise.all(
        customers.map(customer =>
            apiRequest(`/accounts/customer/${customer.id}`)
        )
    );

    const allAccounts = accounts.flat();

    const table = document.getElementById("accountTableBody");

    table.innerHTML = allAccounts.map(account => `
        <tr>
            <td>${escapeHTML(account.accountNumber)}</td>
            <td>${escapeHTML(account.customerName)}</td>
            <td>${escapeHTML(account.accountType)}</td>
            <td>${formatCurrency(account.balance)}</td>
        </tr>
    `).join("");

    document.getElementById("totalAccounts").textContent =
        allAccounts.length;

    const totalBalance = allAccounts.reduce(
        (total, account) => total + Number(account.balance || 0),
        0
    );

    document.getElementById("totalBalance").textContent =
        formatCurrency(totalBalance);
}

// Create customer
document.getElementById("customerForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const form = event.currentTarget;

        if (!startFormSubmission(form)) {
            return;
        }

        try {
            const customer = {
                fullName: document.getElementById("fullName").value.trim(),
                email: document.getElementById("email").value.trim(),
                phoneNumber:
                    document.getElementById("phoneNumber").value.trim()
            };

            if (!customer.fullName || !customer.email) {
                throw new Error("Name and email are required.");
            }

            await apiRequest("/customers", {
                method: "POST",
                body: JSON.stringify(customer)
            });

            form.reset();

            alert("Customer created successfully!");

            await refreshData();

        } catch (error) {
            alert(error.message);
        } finally {
            finishFormSubmission(form);
        }
    }
);

// Create bank account
document.getElementById("accountForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const form = event.currentTarget;

        if (!startFormSubmission(form)) {
            return;
        }

        try {
            const customerId = Number(
                document.getElementById("customerId").value
            );

            const account = {
                customerId,
                accountType:
                    document.getElementById("accountType").value
            };

            if (!Number.isSafeInteger(customerId) || customerId <= 0) {
                throw new Error("Please enter a valid customer ID.");
            }

            if (!account.accountType) {
                throw new Error("Please select an account type.");
            }

            const result = await apiRequest("/accounts", {
                method: "POST",
                body: JSON.stringify(account)
            });

            form.reset();

            alert(
                `Account created successfully!\nAccount Number: ${result.accountNumber}`
            );

            await refreshData();

        } catch (error) {
            alert(error.message);
        } finally {
            finishFormSubmission(form);
        }
    }
);

// Generate a unique idempotency key for each new transaction
function generateIdempotencyKey() {
    return crypto.randomUUID();
}

// Submit transaction
async function submitTransaction(endpoint, requestBody) {
    const idempotencyKey = generateIdempotencyKey();

    return await apiRequest(`/transactions/${endpoint}`, {
        method: "POST",
        headers: {
            "Idempotency-Key": idempotencyKey
        },
        body: JSON.stringify(requestBody)
    });
}

// Deposit
document.getElementById("depositForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const form = event.currentTarget;

        if (!startFormSubmission(form)) {
            return;
        }

        try {
            const request = {
                accountNumber:
                    document.getElementById("depositAccount").value.trim(),
                amount: Number(
                    document.getElementById("depositAmount").value
                ),
                description:
                    document.getElementById("depositDescription").value.trim()
            };

            validateAmount(request.amount);

            if (!request.accountNumber) {
                throw new Error("Please enter an account number.");
            }

            const result = await submitTransaction("deposit", request);

            form.reset();

            showMessage(
                `Deposit successful! Reference: ${result.transactionReference}`
            );

            await refreshAfterOperation("Deposit");

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            finishFormSubmission(form);
        }
    }
);

// Withdrawal
document.getElementById("withdrawForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const form = event.currentTarget;

        if (!startFormSubmission(form)) {
            return;
        }

        try {
            const request = {
                accountNumber:
                    document.getElementById("withdrawAccount").value.trim(),
                amount: Number(
                    document.getElementById("withdrawAmount").value
                ),
                description:
                    document.getElementById("withdrawDescription").value.trim()
            };

            validateAmount(request.amount);

            if (!request.accountNumber) {
                throw new Error("Please enter an account number.");
            }

            const result = await submitTransaction("withdraw", request);

            form.reset();

            showMessage(
                `Withdrawal successful! Reference: ${result.transactionReference}`
            );

            await refreshAfterOperation("Withdrawal");

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            finishFormSubmission(form);
        }
    }
);

// Transfer
document.getElementById("transferForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const form = event.currentTarget;

        if (!startFormSubmission(form)) {
            return;
        }

        try {
            const request = {
                sourceAccountNumber:
                    document.getElementById("sourceAccount").value.trim(),

                destinationAccountNumber:
                    document.getElementById("destinationAccount").value.trim(),

                amount: Number(
                    document.getElementById("transferAmount").value
                ),

                description:
                    document.getElementById("transferDescription").value.trim()
            };

            validateAmount(request.amount);

            if (
                !request.sourceAccountNumber ||
                !request.destinationAccountNumber
            ) {
                throw new Error("Please enter both account numbers.");
            }

            if (
                request.sourceAccountNumber ===
                request.destinationAccountNumber
            ) {
                throw new Error(
                    "Source and destination accounts must be different."
                );
            }

            const result = await submitTransaction("transfer", request);

            form.reset();

            showMessage(
                `Transfer successful! Reference: ${result.transactionReference}`
            );

            await refreshAfterOperation("Transfer");

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            finishFormSubmission(form);
        }
    }
);

// Load transaction history
document.getElementById("historyForm").addEventListener(
    "submit",
    async event => {
        event.preventDefault();

        const form = event.currentTarget;

        if (!startFormSubmission(form)) {
            return;
        }

        try {
            const accountNumber =
                document.getElementById("historyAccount").value.trim();

            if (!accountNumber) {
                throw new Error("Please enter an account number.");
            }

            const history = await apiRequest(
                `/transactions/account/${encodeURIComponent(accountNumber)}/history`
            );

            const table = document.getElementById("historyTableBody");

            if (!history.length) {
                table.innerHTML = `
                    <tr>
                        <td colspan="7">No transactions found.</td>
                    </tr>
                `;
                return;
            }

            table.innerHTML = history.map(transaction => `
                <tr>
                    <td>${escapeHTML(transaction.transactionReference)}</td>
                    <td>${escapeHTML(transaction.transactionType)}</td>
                    <td>${formatCurrency(transaction.amount)}</td>
                    <td>${escapeHTML(transaction.status)}</td>
                    <td>${escapeHTML(transaction.sourceAccountNumber || "-")}</td>
                    <td>${escapeHTML(transaction.destinationAccountNumber || "-")}</td>
                    <td>${escapeHTML(
                        transaction.createdAt
                            ? new Date(transaction.createdAt).toLocaleString("en-IN")
                            : "-"
                    )}</td>
                </tr>
            `).join("");

        } catch (error) {
            showMessage(error.message, "error");
        } finally {
            finishFormSubmission(form);
        }
    }
);

// Refresh dashboard data
async function refreshData() {
    await loadCustomers();
    await loadAccounts();
}

// Initial dashboard loading
async function initializeDashboard() {
    try {
        await refreshData();
    } catch (error) {
        console.error("Dashboard loading failed:", error);

        alert(
            "Unable to load dashboard data. Check whether the backend is running."
        );
    }
}

// Start application
initializeDashboard();
