package main

import (
	"context"
	"errors"
	"fmt"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"transaction-processing-engine/handlers"
	"transaction-processing-engine/services"
	"transaction-processing-engine/storage"
)

// SetupRouter initializes and configures the HTTP router with all API endpoints.
func SetupRouter(store *storage.MemoryStore, txService *services.TransactionService) http.Handler {
	mux := http.NewServeMux()

	txHandler := handlers.NewTransactionHandler(txService)
	balanceHandler := handlers.NewBalanceHandler(txService)
	historyHandler := handlers.NewHistoryHandler(txService)

	// Register REST API endpoints
	mux.HandleFunc("/api/transaction", txHandler.HandleTransaction)
	mux.HandleFunc("/api/card/balance/{cardNumber}", balanceHandler.HandleBalance)
	mux.HandleFunc("/api/card/transactions/{cardNumber}", historyHandler.HandleHistory)

	return mux
}

func main() {
	log.Println("Starting Transaction Processing Engine...")

	// 1. Initialize in-memory storage with pre-seeded sample cards
	store := storage.NewMemoryStore()

	// 2. Initialize transaction service
	txService := services.NewTransactionService(store)

	// Display seeded sample cards
	cards := store.GetAllCards()
	log.Printf("In-memory storage initialized with %d sample cards:\n", len(cards))
	for _, card := range cards {
		fmt.Printf(" - Card: %s | Holder: %-14s | Balance: $%8.2f | Status: %-7s\n",
			card.CardNumber, card.CardHolder, card.Balance, card.Status)
	}

	// 3. Register endpoints
	router := SetupRouter(store, txService)

	// 4. Configure HTTP Server on port 8080 with timeouts
	server := &http.Server{
		Addr:         ":8080",
		Handler:      router,
		ReadTimeout:  10 * time.Second,
		WriteTimeout: 10 * time.Second,
		IdleTimeout:  30 * time.Second,
	}

	// Channel to listen for errors coming from the listener
	serverErrors := make(chan error, 1)

	// Start server in background goroutine
	go func() {
		log.Printf("HTTP Server listening on http://localhost%s\n", server.Addr)
		if err := server.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			serverErrors <- err
		}
	}()

	// Channel to listen for interrupt/terminate signal from OS
	shutdown := make(chan os.Signal, 1)
	signal.Notify(shutdown, os.Interrupt, syscall.SIGTERM)

	// Block until a signal is received or an error occurs
	select {
	case err := <-serverErrors:
		log.Fatalf("Server startup error: %v", err)
	case sig := <-shutdown:
		log.Printf("Received shutdown signal (%v). Initiating graceful shutdown...", sig)

		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()

		if err := server.Shutdown(ctx); err != nil {
			log.Printf("Graceful shutdown failed, forcing close: %v", err)
			_ = server.Close()
		}
		log.Println("Transaction Processing Engine server stopped cleanly.")
	}
}
